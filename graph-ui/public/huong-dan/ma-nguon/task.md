# task: việc chạy ở nền

Có những việc mất vài phút tới vài giờ: nhập một file 10 triệu dòng, chạy PageRank, dựng chỉ mục. Trình duyệt không thể giữ một yêu cầu HTTP lâu như vậy. Cách làm: nhận việc, trả lời ngay "đã nhận, số hiệu 12", rồi làm sau lưng. Màn hình hỏi lại định kỳ xem tới đâu.

Module này là **hàng đợi việc**. Nó không biết từng việc làm gì. Module nào có việc thì viết một [`TaskHandler`](task/tac-vu.md#taskhandlerjava).

## Bản đồ thư mục

```text
task/
  package-info.java
  api/
    BackgroundTasks.java
    package-info.java
    TaskHandler.java
    TaskRun.java
  application/
    TaskRunner.java
    TaskService.java
    TaskSubmitted.java
  event/
    package-info.java
    TaskCancelled.java
    TasksDeleted.java
  model/
    package-info.java
    Task.java
  persistence/
    TaskFilter.java
    TaskRepository.java
  web/
    TaskController.java
```

## Đời của một tác vụ

```text
            start()                 xong
   NEW ───────────────► RUNNING ───────────► SUCCESS
    ▲                      │ │
    │ giveBack / requeue   │ └── báo lỗi ───► FAILED
    └──────────────────────┘
   NEW hoặc RUNNING ───── người dùng hủy ───► CANCELLED
```

Mũi tên quay lại là điểm hay: máy chủ tắt giữa chừng thì việc **không mất**, nó về hàng đợi và được làm lại. Vì vậy mọi việc phải viết sao cho **chạy lại từ đầu vẫn an toàn**.

## Hàng đợi là một bảng SQL

Không dùng Kafka hay Redis cho việc này. Lý do:

1. Gửi việc nằm **cùng giao dịch** với thay đổi sinh ra nó. Ví dụ thêm chỉ mục: khai báo chỉ mục và việc dựng cùng được lưu hoặc cùng không.
2. Xem được danh sách, tìm được, đếm được bằng SQL thường.
3. Bớt một hệ thống phải vận hành.

## Ai gửi việc gì

| Module | Việc |
|---|---|
| [`graphdata`](graphdata.md) | Dựng và dọn chỉ mục, dọn loại đã xóa |
| [`query`](query.md) | Câu truy vấn chạy nền |
| [`algorithm`](algorithm.md) | Thuật toán toàn đồ thị |
| [`ingest`](ingest.md) | Nhập dữ liệu |
| [`ai`](ai.md) | Đọc tài liệu, rút đỉnh và cạnh từ văn bản |
| [`operations`](operations.md) | Sao lưu, khôi phục |

## Viết thêm một loại tác vụ

```java
@Component
class DemTask implements TaskHandler {
    record Input(String loai) {}

    @Override public String type() { return "dem_dinh"; }       // không trùng với loại nào

    @Override public Object run(TaskRun run) {
        Input input = run.input(Input.class);
        for (int i = 0; i < 100; i++) {
            run.progress(i);                                    // báo tiến độ, cũng là chỗ dừng khi bị hủy
            // … làm một phần việc …
        }
        return Map.of("so_dinh", 42);                           // thành JSON, hiện ở màn hình Tác vụ
    }
}
```

Gửi: `tasks.submit(graph, "dem_dinh", "Đếm đỉnh loại người", new Input("nguoi"))`. Không phải đăng ký ở đâu nữa, Spring tự gom mọi `TaskHandler`.

## Tác vụ hệ thống và tác vụ của người dùng

| | Hệ thống | Người dùng |
|---|---|---|
| Ví dụ | Dựng chỉ mục | Chạy PageRank |
| Hủy được không | Không, vì dữ liệu sẽ dở dang | Được |
| Chạy với quyền của | Hệ thống | Người gửi, **quyền lúc chạy** chứ không phải lúc gửi |
| Cùng một đồ thị | Mỗi lúc một việc, theo thứ tự gửi | Chạy song song được |
| Máy sập giữa chừng 3 lần | Vẫn làm lại | Dừng, báo lỗi |

## Khi có nhiều máy chủ

Chỉ **máy chính** chạy tác vụ. [`TaskRunner`](task/tac-vu.md#taskrunnerjava) nghe sự kiện "vừa lên làm máy chính" để bắt đầu, "vừa thôi vai" để dừng.

## Mã nguồn từng dòng

- [Toàn bộ module](task/tac-vu.md): 16 file, thư mục `task`, `task/api`, `task/event`, `task/model`, `task/web`, `task/application`, `task/persistence`.
