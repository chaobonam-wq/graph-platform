# execution: chạy có giới hạn, dừng được

Một người gõ câu truy vấn đi qua mười triệu cạnh. Không có gì chặn thì câu đó chiếm máy chủ cả tiếng, và mọi người khác ngồi chờ. Module này là **người gác cổng**: mọi câu Cypher, Gremlin và mọi thuật toán đều chạy bên trong nó.

Nó trả lời năm câu hỏi:

| Câu hỏi | Lớp |
|---|---|
| Câu này được chạy bao lâu, đọc bao nhiêu? | [`QueryLimits`](execution/chay.md#querylimitsjava), [`ExecutionBudget`](execution/hop-dong.md#executionbudgetjava) |
| Bao nhiêu câu được chạy cùng lúc? | [`ExecutionEngine`](execution/chay.md#executionenginejava) |
| Kẹt trong một vòng lặp của thư viện thì dừng kiểu gì? | [`TimeoutInterrupter`](execution/chay.md#timeoutinterrupterjava) |
| Ai đang chạy gì, dừng giúp tôi được không? | [`RunningWorkRegistry`](execution/chay.md#runningworkregistryjava) |
| Câu nặng thì có nhờ thêm luồng khác được không? | [`ParallelExecutor`](execution/hop-dong.md#parallelexecutorjava), [`HelperThreadPool`](execution/chay.md#helperthreadpooljava) |

## Bản đồ thư mục

```text
execution/
  package-info.java
  api/
    ExecutionService.java
    package-info.java
    RunningWork.java
  runtime/
    ExecutionEngine.java
    HelperThreadPool.java
    QueryLimits.java
    RunningWorkRegistry.java
    TimeoutInterrupter.java
  session/
    DrawableGraph.java
    ExecutionBudget.java
    HelperThreads.java
    LimitedGraphSession.java
    package-info.java
    ParallelExecutor.java
    WriteNeeded.java
  traversal/
    package-info.java
    ShortestPaths.java
```

| Thư mục | Việc |
|---|---|
| `api` | Nhờ chạy một việc, xem việc nào đang chạy, xin dừng: [`ExecutionService`](execution/hop-dong.md#executionservicejava), [`RunningWork`](execution/hop-dong.md#runningworkjava) |
| `session` | Đồ thị khi nhìn qua giới hạn: mỗi lần đọc đều được đếm: [`LimitedGraphSession`](execution/hop-dong.md#limitedgraphsessionjava), [`ExecutionBudget`](execution/hop-dong.md#executionbudgetjava) |
| `traversal` | Một phép đi trên đồ thị mà cả Cypher lẫn thuật toán cùng cần: [`ShortestPaths`](execution/hop-dong.md#shortestpathsjava) |
| `runtime` | Máy móc bên trong, module khác không thấy |

## Hai mức giới hạn

Các số nằm trong `application.properties`, sửa được mà không phải viết lại code:

| | Chạy ngay (người dùng ngồi chờ) | Chạy ở nền (tác vụ) |
|---|---|---|
| Thời gian | 30 giây | 10 phút |
| Số đỉnh và cạnh được đọc | 800.000 | 10.000.000 |
| Số kết quả | 1.000 | 10.000 |

Vì sao giới hạn cả **số lần đọc**, không chỉ thời gian? Máy nhanh thì trong 30 giây đọc được rất nhiều, làm ổ đĩa và bộ nhớ đệm bị chiếm hết. Số lần đọc thì như nhau trên mọi máy.

## Chuyện gì xảy ra khi bấm "Chạy"

```text
Luồng của yêu cầu HTTP                 Luồng "query-3" (tối đa 8 luồng)
───────────────────────                ────────────────────────────────
runNow(đồ thị, câu, việc)
  await: xếp việc vào hàng ──────────► limited: đặt chuông (TimeoutInterrupter)
  ngồi chờ kết quả                              phát ngân sách (ExecutionBudget)
                                                ghi tên vào sổ (RunningWorkRegistry)
                                                data.read( chạy việc )
                                                  │ mỗi lần đọc: budget.read()
                                                  │ câu chạy quá 2 ms: gọi thêm luồng (ParallelExecutor)
                                                  ▼
                                       câu cần ghi? ném WriteNeeded
                                         └► chạy lại từ đầu trong data.write
  nhận kết quả ◄──────────────────────
```

Hai điều đáng chú ý:

- **Hàng chờ có 100 chỗ.** Đầy thì trả lời ngay "đang quá nhiều câu", mã 429. Nhận hết rồi để mọi người chờ mười phút thì tệ hơn.
- **Luôn thử đọc trước.** Phần lớn câu chỉ đọc, mà đọc thì không giữ khóa của ai. Gặp mệnh đề ghi thì mới làm lại trong giao dịch ghi. Nhờ vậy không cần đoán trước câu có ghi hay không.

## Tổ luồng: nhanh hơn mà kết quả y hệt

Đây là phần khó nhất module. Ý tưởng tên là *Morsel-Driven Parallelism* ("morsel" là miếng nhỏ), lấy từ các cơ sở dữ liệu hiện đại.

Ví dụ: tính tổng tiền của một triệu lần chuyển. Chia thành nhiều miếng, xếp hàng: miếng 1, 2, 3… Luồng nào rảnh lấy miếng kế tiếp. Luồng chính nhận kết quả **theo đúng thứ tự miếng 1, 2, 3**, dù miếng 3 xong trước. Vì vậy kết quả giống hệt khi chạy một luồng, kể cả thứ tự dòng.

Hai tình huống khó và cách giải:

| Tình huống | Cách giải |
|---|---|
| Miếng 5 có một đỉnh nhiều cạnh khủng khiếp, mọi người khác xong hết rồi ngồi chờ | Luồng làm miếng 5 thấy có người rảnh thì **nhả bớt**: cắt phần chưa làm thành nhiều miếng, chèn ngay sau miếng 5 |
| Một luồng giúp việc gặp lỗi | Bỏ kết quả của nó, luồng chính **tự làm lại** miếng đó. Lỗi thật thì hiện ra đúng như khi chạy một luồng |

## Muốn sửa thì đụng vào đâu

| Muốn | Mở |
|---|---|
| Cho câu chạy lâu hơn, đọc nhiều hơn | `graph.query.*` trong `application.properties` |
| Đổi lời báo khi quá giới hạn | [`ExecutionBudget`](execution/hop-dong.md#executionbudgetjava) |
| Đếm thêm một loại tài nguyên, ví dụ số byte gửi đi | [`ExecutionBudget`](execution/hop-dong.md#executionbudgetjava), rồi gọi ở [`LimitedGraphSession`](execution/hop-dong.md#limitedgraphsessionjava) |
| Tắt việc chạy nhiều luồng để tìm lỗi | `graph.query.parallel=1` |

## Ba cái bẫy

1. **Vòng lặp mới phải gọi `budget.step()`.** Quên thì vòng lặp đó không dừng được bằng đường thường, chỉ còn cách ngắt luồng.
2. **Đừng ngắt luồng khi nó đang đọc ghi SQL.** H2 bị ngắt giữa chừng thì đóng cả file dữ liệu. [`TimeoutInterrupter.quietly`](execution/chay.md#timeoutinterrupterquietly) sinh ra vì chuyện này.
3. **Đọc bộ nhớ từ nhiều luồng thì phải qua khóa.** Trong [`ParallelExecutor`](execution/hop-dong.md#parallelexecutorjava), mọi trường không có chữ `volatile` chỉ được đụng tới khi đang giữ `lock`.

## Mã nguồn từng dòng

- [Hợp đồng, phiên có giới hạn và cách nối bảng](execution/hop-dong.md): 13 file, thư mục `execution`, `execution/api`, `execution/session`, `execution/traversal`.
- [Phần chạy](execution/chay.md): 5 file, thư mục `execution/runtime`.
