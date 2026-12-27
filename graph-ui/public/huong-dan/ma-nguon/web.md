# web: khuôn chung của mọi câu trả lời

Ứng dụng có 199 địa chỉ API, do 10 module viết ra. Người gọi muốn chúng giống nhau: cùng một khuôn trả lời, cùng cách báo lỗi, cùng cách phân trang. Module này lo phần giống nhau đó, để mỗi controller chỉ còn lại phần riêng của nó.

Đây là module nhỏ và **không biết gì về đồ thị**. Đọc trong nửa giờ là hết, nên hợp để bắt đầu.

## Một yêu cầu HTTP, cho người chưa biết

Bấm một nút trên trang web là trình duyệt gửi đi vài dòng chữ:

```text
GET /api/v1.3/graphspaces/DEFAULT/graphs?page_no=1&page_size=10
Cookie: GRAPH_SESSION=…
```

| Phần | Nghĩa |
|---|---|
| `GET` | *Phương thức*: `GET` là đọc, `POST` là tạo hoặc chạy, `PUT` là sửa, `DELETE` là xóa |
| `/api/v1.3/…` | *Địa chỉ*: muốn thứ gì |
| `?page_no=1` | *Tham số*: thêm chi tiết |
| `Cookie: …` | *Dòng đầu yêu cầu* (*header*): thông tin kèm theo, như tôi là ai |

Và nhận về:

```json
{"status": 200, "data": {"records": [], "total": 0}, "message": "", "path": ""}
```

Con số `status` nói kết quả:

| Mã | Nghĩa | Ai phải làm gì |
|---|---|---|
| 200 | Được | |
| 400 | Yêu cầu sai | Người gọi sửa lại |
| 401 | Chưa biết bạn là ai | Đăng nhập |
| 403 | Biết rồi, nhưng không được phép | Xin quyền |
| 404 | Không có thứ đó | Xem lại tên |
| 409 | Đụng với dữ liệu đang có | Xem lại rồi thử |
| 429 | Đang quá bận | Chờ rồi thử lại |
| 500 | Máy chủ có lỗi trong code | Lập trình viên đọc nhật ký |
| 502 | Máy chủ khác mà ta cần không trả lời | Kiểm tra dịch vụ AI, nguồn dữ liệu |
| 503 | Tạm chưa phục vụ được | Chờ rồi thử lại |

## Bản đồ thư mục

```text
web/
  package-info.java
  api/
    ApiPaths.java
    Audit.java
    AuditTarget.java
    Envelope.java
    ErrorAnswers.java
    ErrorStatus.java
    EventStream.java
    package-info.java
    RequestCache.java
    RequestId.java
  config/
    ApiErrors.java
    EnvelopeAdvice.java
    PagingArgument.java
    RequestTraceFilter.java
    WebConfig.java
```

| Thư mục | Ai dùng |
|---|---|
| `api` | Những thứ controller ở module khác **gọi tới** |
| `config` | Những thứ Spring tự dùng ở phía sau. Module khác không thấy |

Đó là cách chia chung của cả dự án: `api` là cửa mở, còn lại là chuyện trong nhà.

## Một yêu cầu đi qua những đâu

```text
trình duyệt
   │
   ▼
[ForwardFilter]        chỉ khi chạy cụm: chuyển sang máy chính            (module cluster)
[Spring Security]      phiên đăng nhập, chống giả mạo yêu cầu
[AccessFilter]         token, địa chỉ mạng, RequestCache.start              (module auth)
   │
   ▼
[AuditInterceptor, MemoryGuard]   ghi nhật ký, từ chối khi hết bộ nhớ    (module operations)
   │
   ▼
[PagingArgument]       ?page_no=1&page_size=10  ─►  Paging               ◄── module này
[kiểm quyền theo nhãn @Allow]                                            (module auth)
   │
   ▼
CONTROLLER  ─►  service  ─►  …
   │                 │
   │ kết quả         │ lỗi
   ▼                 ▼
[EnvelopeAdvice]   [ApiErrors]                                           ◄── module này
   └────────┬────────┘
            ▼
{"status": …, "data": …, "message": …, "path": …}
```

## Viết một địa chỉ API mới, từ đầu tới cuối

```java
@RestController
@RequestMapping(ApiPaths.GRAPH + "/notes")
class NoteController {
    private final Graphs graphs;
    private final NoteService notes;

    NoteController(Graphs graphs, NoteService notes) {
        this.graphs = graphs;
        this.notes = notes;
    }

    @Allow.GraphReader
    @GetMapping
    Page<Note> list(@PathVariable String space, @PathVariable String graph, Paging paging) {
        return Page.cut(notes.list(graphs.get(space, graph)), paging);
    }

    record NewNote(String text) {
    }

    @Audit("Thêm ghi chú")
    @Allow.GraphWriter
    @PostMapping
    Note add(@PathVariable String space, @PathVariable String graph, @RequestBody NewNote form) {
        about(form.text());
        return notes.add(graphs.get(space, graph), form.text());
    }
}
```

`Note` và `NoteService` là ví dụ, không có thật trong dự án. Những thứ còn lại đều có thật:

1. `ApiPaths.GRAPH` để đường dẫn giống mọi nơi.
2. Đúng **một** nhãn `@Allow.…`. Thiếu thì kiểm thử `AllowTest` báo đỏ.
3. Có `@Audit("…")` nếu không phải `GET`. Thiếu cũng báo đỏ.
4. Trả về đối tượng thường. Không tự bọc, không tự bắt lỗi.
5. Muốn báo lỗi thì ném [`DomainException`](shared/chung.md#domainexceptionjava) bằng `bad`, `missing`, `conflict`…
6. Đặt tên record của phần thân cho riêng, đừng lại là `Form`, để trang tài liệu API không lẫn.

## Cấu hình

| Khóa | Nghĩa |
|---|---|
| `graph.ui.directory` | Thư mục chứa giao diện đã đóng gói |
| `spring.servlet.multipart.max-file-size` | File lớn nhất gửi lên qua form, 20 MB |
| `spring.jackson.property-naming-strategy` | `SNAKE_CASE`: Java viết `pageSize`, JSON viết `page_size` |

## Muốn sửa thì đụng vào đâu

| Muốn | Đụng vào |
|---|---|
| Đổi mã HTTP của một loại lỗi | [`ErrorStatus`](web/http.md#errorstatusjava) |
| Thêm một loại lỗi | [`ErrorCode`](shared/chung.md#errorcodejava); trình biên dịch sẽ chỉ chỗ còn thiếu |
| Đổi câu trả lời cho một lỗi của Spring | [`ApiErrors.handle`](web/http.md#apierrorshandle) |
| Đổi cách viết ngày giờ trong JSON | [`WebConfig.json`](web/http.md#webconfigjson) |
| Đổi phiên bản API | [`ApiPaths`](web/http.md#apipathsjava), và `graph-ui` |

## Chỗ còn yếu, biết để không ngạc nhiên

- Vài kiểu yêu cầu sai đang nhận mã 500 thay vì 400: tham số không đúng kiểu, gửi file mà quên kiểu `multipart`. Chỗ sửa là [`ApiErrors.handle`](web/http.md#apierrorshandle).
- Người dùng đóng trang giữa lúc AI đang trả lời thì nhật ký có thể có một dòng lỗi. Không hỏng gì.
- Các địa chỉ lạ như `/gremlin` trả về trang chính của giao diện chứ không phải 404, vì máy chủ tưởng là một màn hình.

## Kiểm thử

Module này không có file kiểm thử riêng. Nó được kiểm qua các kiểm thử đi từ ngoài vào:

| File | Kiểm gì |
|---|---|
| `ApiTest`, `AccountApiTest` | Khuôn trả lời, mã lỗi, phân trang, file giao diện |
| `RequestCostTest` | Đếm số câu SQL của một yêu cầu. [`RequestCache`](web/http.md#requestcachejava) hỏng là file này báo đỏ |

## Mã nguồn từng dòng

- [Toàn bộ module](web/http.md): 16 file, thư mục `web`, `web/api`, `web/config`.
