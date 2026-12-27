# Học lập trình qua chính dự án này

Bộ tài liệu này dạy Java, Spring, kiến trúc, web và bảo mật, cơ sở dữ liệu, lý thuyết đồ thị, thuật toán, hệ phân tán, AI và công cụ làm việc bằng **một ví dụ duy nhất**, đi từ trang đầu tới trang cuối:

```text
An ──quen, từ năm 2020──> Bình
```

Một câu ngắn như vậy mà đi qua gần hết ngành phần mềm: nó là một đối tượng trong Java, một nhóm dòng trong RocksDB, một mẫu trong câu truy vấn, một mục trong cuốn sổ chung của ba máy chủ, và một nguồn `[1]` trong câu trả lời của AI. Mỗi trang nhìn nó từ một phía.

Bạn chỉ cần biết biến, `if`, vòng lặp và hàm. Phần còn lại được giải thích từ đầu.

Muốn nhìn hết một lượt xem có những gì để học, mở [Bản đồ kiến thức](ban-do-kien-thuc.md): 283 khái niệm, mỗi cái một câu, kèm chỗ dùng trong dự án và chỗ học.

## 1. Mười bốn trang

| Trang | Bạn sẽ hiểu | Kiến thức |
|---|---|---|
| [1. Java căn bản](01-java-co-ban.md) | "An quen Bình" thành đối tượng Java ra sao | OOP, record, enum, sealed, generics, collections, lambda, stream, Optional, exception, byte và chữ |
| [2. Java nâng cao](02-java-nang-cao.md) | Hai người cùng sửa một lúc thì chuyện gì xảy ra | Bộ nhớ JVM, dọn rác, khóa, deadlock, luồng ảo, reflection, annotation, JNI |
| [3. Spring](03-spring.md) | Từ một địa chỉ web tới một phương thức Java | IoC, DI, MVC, Security, giao dịch, Data JDBC, sự kiện, hẹn giờ, Actuator |
| [4. Thiết kế phần mềm](04-thiet-ke.md) | Vì sao mã được chia như vậy | SOLID, mẫu thiết kế, Modular Monolith, Hexagonal |
| [5. Cơ sở dữ liệu](05-luu-tru.md) | Cạnh An → Bình nằm trên đĩa thành những byte nào | SQL, chỉ mục, RocksDB, mã hóa khóa, ảnh chụp, ACID, chốt hai pha |
| [6. Thuật toán](06-thuat-toan.md) | An tới Chi đi đường nào, ai quan trọng nhất | O lớn, CSR, BFS, Dijkstra, PageRank, union-find, Louvain, chạy song song |
| [7. Bộ máy truy vấn](07-truy-van.md) | Máy đọc hiểu câu Cypher bằng cách nào | Lexer, parser, cây cú pháp, kế hoạch chạy, tối ưu, PROFILE |
| [8. Hệ phân tán](08-phan-tan.md) | Một máy chết mà dữ liệu vẫn còn, vẫn đúng | Raft, bầu máy chính, sao chép, failover, fencing, idempotent |
| [9. Dữ liệu vào và ra](09-du-lieu.md) | Đưa hàng triệu dòng vào mà không sợ mất điện | ETL, CSV, bảng quan hệ thành đồ thị, Kafka, Outbox, việc chạy nền |
| [10. AI](10-ai.md) | Hỏi bằng tiếng Việt mà câu trả lời có căn cứ | LLM, prompt, embedding, Lucene, hybrid search, RRF, RAG, MCP, agent, người duyệt |
| [11. Kiểm thử và vận hành](11-kiem-thu-van-hanh.md) | Làm sao biết nó đúng, và vẫn đúng tháng sau | Maven, JUnit, kiểm thử kiến trúc, đo tốc độ, Docker, theo dõi |
| [12. Web và bảo mật](12-web-va-bao-mat.md) | Bấm một nút trên trình duyệt thì chuyện gì xảy ra, và kẻ xấu chen vào ở đâu | HTTP, cookie, phiên, băm mật khẩu, JWT, OpenID Connect, phân quyền, XSS, CSRF, SSRF, SSE |
| [13. Lý thuyết đồ thị](13-do-thi.md) | Vì sao vẽ dữ liệu thành chấm và mũi tên lại có ích | Đỉnh, cạnh, bậc, đường đi, chu trình, mô hình hóa, schema, Cypher và Gremlin |
| [14. Công cụ làm việc](14-cong-cu.md) | Những thứ dùng mỗi ngày mà ít sách dạy | Cửa sổ lệnh, Git, đọc vết lỗi, gỡ lỗi, JFR, nhật ký, Docker, theo dõi |

Trang nào cũng có cùng một nhịp: so sánh với đời thường, mã thật của dự án, cách đọc đoạn mã đó, một chương trình nhỏ để tự gõ, rồi bài tập có lời giải.

## 2. Nên đọc theo thứ tự nào

| Bạn đang ở đâu | Đọc |
|---|---|
| Mới biết Java | 1 → 14 (mục 1 đến 5) → 12 (mục 1 đến 3) → 3 → 2 (mục 1 đến 5) → 5 → 4, rồi mới tới phần còn lại |
| Chưa từng nghe "đồ thị" | 13 → 6 → 7 |
| Đã làm Spring, muốn lên tay | 2 → 5 → 4 → 11 → 9 |
| Thích thuật toán và cách máy chạy | 1 → 6 → 5 → 7 |
| Muốn làm AI | 1 → 3 → 5 (mục 1 đến 4) → 10 |
| Chuẩn bị phỏng vấn backend | 2, 3, 5, 8, 12, phần "Nhớ lại nhanh" cuối mỗi trang, và [Bản đồ kiến thức](ban-do-kien-thuc.md) để tự hỏi mình |
| Sẽ nuôi hệ thống này | 14 → 11 → 12 → 5 → 8 |

Hai trang nên đọc kỹ nhất là **5** và **2**. Công nghệ đổi vài năm một lần, còn giao dịch, chỉ mục và tranh chấp giữa các luồng thì ở đâu cũng gặp.

## 3. Học một trang như thế nào

1. **Đọc phần "Nói đơn giản"** của cả trang trước, chưa cần xem mã.
2. **Tự gõ** chương trình nhỏ. Gõ chứ đừng chép. Trước khi chạy, đoán xem nó in ra gì.
3. **Phá nó.** Đổi một dòng, đoán kết quả, chạy lại. Chỗ đoán sai chính là chỗ vừa học được.
4. **Mở lớp thật** được nhắc tới. Trong VS Code nhấn `Ctrl+P` rồi gõ tên file.
5. **Làm bài tập trước**, xem lời giải sau.
6. **Kể lại bằng lời của mình** cho người khác, hoặc viết ra năm dòng. Không kể được là chưa hiểu.

> Đừng cố hiểu hết một lớp dài ngay lần đầu. Hỏi ba câu: nó **nhận gì**, **trả gì**, và **hứa điều gì**. Thế là đủ để đi tiếp.

## 4. Chạy các chương trình nhỏ

Khối mã nào mở đầu bằng `// Tự gõ: Ten.java` thì chạy được ngay, không cần Maven hay Spring. Dùng Java 21 trở lên. Lưu thành đúng tên file đó, rồi mở PowerShell tại thư mục chứa nó:

```powershell
chcp 65001
java "-Dstdout.encoding=UTF-8" SoSanh.java
```

Dòng đầu cho cửa sổ hiện được chữ có dấu. Riêng máy chủ của dự án thì cần **Java 25**.

Những khối mã khác mở đầu bằng tên file, ví dụ `// store/engine/GraphStore.java`. Đó là đoạn trích từ mã thật. Đường dẫn tính từ `graph-server/src/main/java/vn/graphplatform/`; tên có đuôi `Test` thì nằm ở `src/test/java`. Dấu `// …` nghĩa là đã lược bớt.

## 5. Dựng đồ thị "An quen Bình" để thực hành

Các trang 5, 6, 7 và 10 dùng một đồ thị bốn người. Tự dựng nó là bài học đầu tiên về schema.

**Bước 1. Khai báo cấu trúc.** Vào **Dữ liệu → Mẫu cấu trúc**, bấm **Tạo mẫu cấu trúc**, đặt tên "An quen Bình", dán đoạn này vào ô **Nội dung cấu trúc** rồi bấm **Lưu**:

```text
schema.propertyKey('tên').asText().ifNotExist().create();
schema.propertyKey('tuổi').asInt().ifNotExist().create();
schema.propertyKey('từ_năm').asInt().ifNotExist().create();
schema.vertexLabel('người').properties('tên', 'tuổi').primaryKeys('tên').nullableKeys('tuổi').ifNotExist().create();
schema.edgeLabel('quen').link('người', 'người').properties('từ_năm').nullableKeys('từ_năm').ifNotExist().create();
schema.indexLabel('người_theo_tuổi').onV('người').by('tuổi').range().ifNotExist().create();
```

Đọc từng dòng: có ba thuộc tính; có loại đỉnh `người`, phân biệt nhau bằng `tên`; có loại cạnh `quen` nối người với người; và có một chỉ mục để tìm nhanh theo tuổi.

**Bước 2. Tạo đồ thị.** Vào **Dữ liệu → Danh sách đồ thị**, bấm **Tạo đồ thị**, đặt tên "Học tập", ở ô **Mẫu cấu trúc** chọn mẫu vừa tạo, bấm **Tạo**.

**Bước 3. Thêm bốn người.** Vào **Phân tích → Truy vấn đồ thị**, dán vào ô **Câu truy vấn** rồi bấm **Chạy truy vấn**:

```text
CREATE (an:người {tên: 'An', tuổi: 25}),
       (bình:người {tên: 'Bình', tuổi: 30}),
       (chi:người {tên: 'Chi', tuổi: 28}),
       (dung:người {tên: 'Dung', tuổi: 22}),
       (dung)-[:quen {từ_năm: 2021}]->(an),
       (an)-[:quen {từ_năm: 2020}]->(bình),
       (bình)-[:quen {từ_năm: 2019}]->(chi)
```

**Bước 4. Nhìn thành quả.**

```text
MATCH (a:người)-[q:quen]->(b:người) RETURN a, q, b
```

Bạn sẽ thấy một hàng bốn người: Dung → An → Bình → Chi. Muốn xem máy đã làm những bước nào thì thêm chữ `PROFILE` ở đầu câu. Trang 7 giải thích từng cột của bảng hiện ra.

## 6. Theo dấu một yêu cầu qua các trang

Người dùng bấm nút thêm "An quen Bình". Đây là chặng đường của nó, và trang nói kỹ về từng chặng:

| Chặng | Chuyện gì xảy ra | Trang |
|---|---|---|
| 1 | Trình duyệt gửi JSON kèm cookie tới một địa chỉ web | 12, 3 |
| 2 | Kiểm tra đã đăng nhập chưa, có quyền ghi cạnh `quen` không | 12, 3 |
| 3 | Đổi chữ thành đối tượng Java, sai kiểu thì báo ngay | 1, 9 |
| 4 | Gọi từ web vào phần nghiệp vụ, không đi tắt | 4 |
| 5 | Mở giao dịch, giữ hai đỉnh để không ai xóa mất giữa chừng | 2, 5 |
| 6 | Ghi các dòng xuôi, ngược, theo loại và chỉ mục cùng một lúc | 5 |
| 7 | Chạy nhiều máy thì chờ đa số máy chép xong mới báo thành công | 8 |
| 8 | Để lại một tin trong hộp thư, gửi ra Kafka sau | 9 |
| 9 | Người khác tìm thấy cạnh mới, đường đi và thứ hạng thay đổi theo | 6, 7 |
| 10 | AI trả lời được "An quen ai?" | 10 |
| 11 | Bộ kiểm thử canh cho cả chặng đường đó không hỏng | 11 |

Đọc xong các trang, hãy quay lại bảng này và tự kể mỗi dòng thành một đoạn văn. Kể trôi chảy là bạn đã nắm được dự án.

## 7. Việc nên thử, từ dễ tới khó

| Mức | Việc | Học được |
|---|---|---|
| 1 | Chạy `BytesTest`, đổi một giá trị cho nó đỏ, đọc câu báo lỗi | JUnit, thứ tự byte |
| 1 | Vẽ ra giấy các dòng mà cạnh Bình → Chi tạo ra trong RocksDB | Mã hóa khóa |
| 2 | Thêm một câu vào `CypherTest` cho một câu truy vấn bạn nghĩ ra | Cypher, kiểm thử |
| 2 | Cho một controller giữ thẳng `JdbcClient`, xem `ModuleTest` chặn lại, rồi trả như cũ | Luật kiến trúc |
| 3 | Thêm hàm Cypher `dao_chu(x)` đảo ngược một chuỗi, trong `query/cypher/eval/Functions` | Bộ máy truy vấn |
| 3 | Thêm địa chỉ web đếm số người quen của một người, có kiểm quyền và bài kiểm thử | Đi trọn các tầng |
| 4 | Đọc thêm một định dạng file mới bằng cách viết một `RowReader` | Strategy, đọc từng dòng |
| 4 | Thêm một thuật toán toàn đồ thị, bắt chước cách `Triangles` làm | CSR, song song |
| 5 | Chạy thử `Dockerfile` và `compose.yaml`, sửa chỗ hỏng | Docker, vận hành |
| 5 | Viết bộ 20 câu hỏi có đáp án để chấm điểm phần hỏi đáp AI | Đánh giá AI |

Trước khi sửa, chép dự án ra một thư mục khác hoặc dùng Git, để hỏng thì quay lại được.

## 8. Bảng tra: kiến thức nào nằm ở đâu

| Muốn học | Trang, mục |
|---|---|
| Interface, đa hình, record, sealed, generics | 1, mục 3 đến 7 |
| Collections, stream, lambda, Optional | 1, mục 8 đến 11 |
| `ConcurrentHashMap`, `AtomicLong`, nhớ sẵn mà không trả bản cũ | 2, mục 4 |
| Khóa, deadlock, thử lại | 2, mục 5 và 6 |
| `ExecutorService`, luồng ảo, `Semaphore`, `CompletableFuture` | 2, mục 7 và 8 |
| JVM, dọn rác, sắp hết bộ nhớ | 2, mục 1 và 10 |
| Bean, constructor injection, `List<GraphDetail>` | 3, mục 1 và 2 |
| Đăng nhập, phân quyền trong Spring | 3, mục 6 |
| HTTP, cookie, phiên, mật khẩu, JWT, OpenID Connect | 12, mục 1 đến 7 |
| Các kiểu tấn công và cách chặn | 12, mục 9 |
| Commit, rollback, proxy | 3, mục 7 |
| SOLID, Strategy, Adapter, Observer, Repository | 4, mục 2 và 3 |
| Modular Monolith, cấm gọi vòng | 4, mục 4 đến 7 |
| Chỉ mục, quét theo tiền tố, ảnh chụp, hạn dùng, sao lưu | 5, mục 7 đến 11 |
| Đồ thị là gì, vẽ dữ liệu thành đồ thị ra sao | 13, mục 1 đến 8 |
| BFS, Dijkstra, PageRank, cộng đồng, tam giác | 6, mục 3 đến 10 |
| Lexer, parser, kế hoạch, chọn chỉ mục | 7, mục 1 đến 8 |
| Raft, fencing, failover | 8, mục 3 đến 10 |
| ETL, Kafka, Outbox, chạy tiếp từ chỗ dở | 9, mục 5 đến 10 |
| Embedding, tìm kiếm trộn, RAG, MCP | 10, mục 6 đến 12 |
| Kiểm thử, kiến trúc, đo tốc độ, Docker | 11, mục 2 đến 11 |
| Cửa sổ lệnh, Git, đọc vết lỗi, gỡ lỗi | 14, mục 1 đến 6 |
| Chương trình chậm, treo, đầy bộ nhớ | 14, mục 8 |
| LSM, MVCC, mức cô lập, DDD, CQRS, CAP, BM25, FastRP | [Bản đồ kiến thức, phần Nói kỹ hơn](ban-do-kien-thuc.md#nói-kỹ-hơn) |

## 9. Những điều nên biết trước

Học từ dự án thật thì cũng nên biết nó **không có** gì:

- **JNI**: dự án không tự viết mã C++. Nó dùng JNI qua thư viện RocksDB. Trang 2 giải thích ranh giới đó và cách tránh rò rỉ bộ nhớ.
- **Spring Batch, Spring Cloud, WebFlux, JPA/Hibernate**: không dùng. Trang 3 và 9 nói lý do. Đi làm vẫn sẽ gặp, nên học thêm từ nguồn khác.
- **Redis, Kafka, PostgreSQL**: là phần tùy chọn. Chạy thử một máy thì không cần cài cái nào.
- **Docker và CI**: có sẵn file nhưng chưa chạy lần nào.
- **Cụm nhiều máy**: mới chạy ba máy chủ trên cùng một máy tính, chưa chạy trên các máy riêng.
- **MCP**: chưa cắm vào một trợ lý AI thật.
- File cũ `docs/HOC-JAVA-SPRING-BOOT.md` nói về bản mã trước đây, nhiều lớp trong đó đã bị xóa. Hãy dùng bộ tài liệu này.

Bắt đầu thôi: [Trang 1. Java căn bản](01-java-co-ban.md).
