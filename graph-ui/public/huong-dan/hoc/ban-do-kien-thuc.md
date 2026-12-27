# Bản đồ kiến thức

Trang này liệt kê **283 khái niệm** có mặt trong dự án, chia thành mười ba mảng. Mỗi dòng trả lời ba câu: *nó là gì*, *ở đâu trong mã thật*, *học kỹ ở trang nào*.

Có ba cách dùng:

- **Tra từ lạ.** Đang đọc mã mà gặp chữ `outbox` hay `quorum`: nhấn `Ctrl+F` trên trang này.
- **Tự chấm điểm.** Che cột "Nghĩa trong một câu", nói bằng lời của mình, rồi mở ra so. Không nói được thì bấm sang bài học.
- **Ôn phỏng vấn.** Người phỏng vấn thường hỏi "dùng cái này ở đâu, vì sao". Cột thứ ba chính là câu trả lời, vì đó là lớp có thật mà bạn mở ra đọc được.

Chỗ nào ghi **kỹ hơn** là khái niệm hay bị hỏi mà các bài học chỉ nói lướt. Chúng được giải thích ngay ở [cuối trang này](#nói-kỹ-hơn).

- [1. Java căn bản](#1-java-căn-bản)
- [2. Java nâng cao](#2-java-nâng-cao)
- [3. Hệ sinh thái Spring](#3-hệ-sinh-thái-spring)
- [4. Kiến trúc phần mềm](#4-kiến-trúc-phần-mềm)
- [5. Cơ sở dữ liệu](#5-cơ-sở-dữ-liệu)
- [6. Lý thuyết đồ thị và mô hình hóa](#6-lý-thuyết-đồ-thị-và-mô-hình-hóa)
- [7. Cấu trúc dữ liệu và thuật toán](#7-cấu-trúc-dữ-liệu-và-thuật-toán)
- [8. Bộ máy ngôn ngữ](#8-bộ-máy-ngôn-ngữ)
- [9. Hệ phân tán](#9-hệ-phân-tán)
- [10. Kỹ thuật dữ liệu](#10-kỹ-thuật-dữ-liệu)
- [11. Kỹ thuật AI](#11-kỹ-thuật-ai)
- [12. Web và bảo mật](#12-web-và-bảo-mật)
- [13. Kiểm thử, công cụ, vận hành](#13-kiểm-thử-công-cụ-vận-hành)
- [Nói kỹ hơn](#nói-kỹ-hơn)
- [Những thứ dự án không dùng](#những-thứ-dự-án-không-dùng)

## 1. Java căn bản

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| Lớp và đối tượng | Khuôn, và chiếc bánh đúc từ khuôn | [`KnownGraphs`](../ma-nguon/catalog/dich-vu.md#knowngraphsjava) | [Trang 1, mục 1](01-java-co-ban.md#1-lớp-và-đối-tượng) |
| Đóng gói | Giấu ruột, chỉ chừa ra vài nút bấm | [`ExecutionBudget`](../ma-nguon/execution/hop-dong.md#executionbudgetjava) | [Trang 1, mục 2](01-java-co-ban.md#2-đóng-gói) |
| Interface | Lời hứa "tôi làm được việc này", chưa nói làm thế nào | [`RowReader`](../ma-nguon/ingest/dinh-dang.md#rowreaderjava) | [Trang 1, mục 3](01-java-co-ban.md#3-interface-và-đa-hình) |
| Đa hình | Cùng một lời gọi, mỗi lớp làm một kiểu | [`Format`](../ma-nguon/ingest/dinh-dang.md#formatjava) | [Trang 1, mục 3](01-java-co-ban.md#3-interface-và-đa-hình) |
| Record | Lớp chỉ để chở dữ liệu, không sửa được sau khi tạo | [`EdgeId`](../ma-nguon/graphdata/kieu.md#edgeidjava) | [Trang 1, mục 4](01-java-co-ban.md#4-record) |
| Bất biến | Đã tạo ra thì không đổi, nên chia cho ai cũng an toàn | [`Schema`](../ma-nguon/schema/kieu.md#schemajava) | [Trang 1, mục 4](01-java-co-ban.md#4-record) |
| Enum | Danh sách đóng của vài giá trị có tên | [`Direction`](../ma-nguon/graphdata/kieu.md#directionjava) | [Trang 1, mục 5](01-java-co-ban.md#5-enum) |
| Sealed interface | Lời hứa chỉ cho vài lớp đã kể tên được nhận | [`Element`](../ma-nguon/graphdata/kieu.md#elementjava) | [Trang 1, mục 6](01-java-co-ban.md#6-sealed-interface-và-so-khớp-kiểu) |
| Pattern matching | `switch` theo kiểu của đối tượng, thiếu nhánh thì không biên dịch | [`Evaluator`](../ma-nguon/query/gia-tri.md#evaluatorjava) | [Trang 1, mục 6](01-java-co-ban.md#6-sealed-interface-và-so-khớp-kiểu) |
| Generics | Hộp ghi rõ đựng thứ gì | [`Page`](../ma-nguon/shared/chung.md#pagejava) | [Trang 1, mục 7](01-java-co-ban.md#7-generics) |
| `List`, `Set`, `Map` | Danh sách có thứ tự, tập không trùng, bảng tra | [`RingsAndRays`](../ma-nguon/algorithm/tu-vai-dinh.md#ringsandraysjava), [`KafkaSource`](../ma-nguon/ingest/noi-nguon.md#kafkasourcejava) | [Trang 1, mục 8](01-java-co-ban.md#8-collections-chọn-đúng-hộp-đựng) |
| `HashMap` và `TreeMap` | Tra nhanh không thứ tự, và tra chậm hơn nhưng có thứ tự | [`KafkaSource`](../ma-nguon/ingest/noi-nguon.md#kafkasourcejava), [`EntityLinker`](../ma-nguon/ai/viet-cau.md#entitylinkerjava) | [Trang 1, mục 8](01-java-co-ban.md#8-collections-chọn-đúng-hộp-đựng) |
| `equals` và `hashCode` | Hai thứ thế nào là bằng nhau; sai thì bảng tra tìm không ra | [`EdgeId`](../ma-nguon/graphdata/kieu.md#edgeidjava) | [Trang 1, mục 8](01-java-co-ban.md#8-collections-chọn-đúng-hộp-đựng) |
| Lambda | Gói một việc lại để đưa cho hàm khác làm | [`WriteBehind`](../ma-nguon/shared/chung.md#writebehindjava) | [Trang 1, mục 9](01-java-co-ban.md#9-lambda-đưa-một-việc-cho-người-khác-làm) |
| Functional interface | Interface chỉ có một hàm, nên viết được bằng lambda | [`LocalAlgorithm`](../ma-nguon/algorithm/may-duyet.md#localalgorithmjava) | [Trang 1, mục 9](01-java-co-ban.md#9-lambda-đưa-một-việc-cho-người-khác-làm) |
| Stream | Dây chuyền lọc, đổi, gom trên một danh sách | [`SchemaText`](../ma-nguon/ai/viet-cau.md#schematextjava) | [Trang 1, mục 10](01-java-co-ban.md#10-stream-dây-chuyền-xử-lý-danh-sách) |
| Optional | Cái hộp nói thẳng "có thể không có" | [`AccountRepository`](../ma-nguon/auth/luat-va-bang.md#accountrepositoryjava) | [Trang 1, mục 11](01-java-co-ban.md#11-optional-nói-rõ-có-thể-không-có) |
| Exception | Báo hỏng và dừng, thay vì trả về một giá trị mơ hồ | [`DomainException`](../ma-nguon/shared/chung.md#domainexceptionjava) | [Trang 1, mục 12](01-java-co-ban.md#12-exception-báo-lỗi-cho-tử-tế) |
| `try-with-resources` | Mở cái gì thì chắc chắn đóng cái đó, kể cả khi có lỗi | [`GraphSessions`](../ma-nguon/graphdata/phien.md#graphsessionsjava) | [Trang 1, mục 12](01-java-co-ban.md#12-exception-báo-lỗi-cho-tử-tế) |
| Unicode, UTF-8 | Mỗi ký tự có một số; tiếng Việt tốn 2, 3 byte một chữ có dấu | [`ByteWriter`](../ma-nguon/store/byte-va-nhat-ky.md#bytewriterjava) | [Trang 1, mục 13](01-java-co-ban.md#13-chữ-tiếng-việt-và-byte) |
| Chuẩn hóa NFC | Hai cách gõ chữ "ế" phải thành cùng một dãy byte | [`WordTokenizer`](../ma-nguon/shared/chung.md#wordtokenizerjava) | [Trang 1, mục 13](01-java-co-ban.md#13-chữ-tiếng-việt-và-byte) |
| Java I/O | Đọc ghi theo dòng chảy byte, từ đầu tới cuối | [`CsvReader`](../ma-nguon/ingest/dinh-dang.md#csvreaderjava) | [Trang 9, mục 2](09-du-lieu.md#2-csv-không-đơn-giản-như-vẻ-ngoài); [kỹ hơn](#java-io-và-nio) |
| Java NIO | Đọc ghi theo khối, nhảy tới chỗ bất kỳ, ép xuống đĩa được | [`LogPosition`](../ma-nguon/cluster/raft.md#logpositionjava), [`ErrorFile`](../ma-nguon/ingest/nap.md#errorfilejava) | [kỹ hơn](#java-io-và-nio) |
| Text block | Chuỗi nhiều dòng trong ba dấu nháy kép | [`GeneralQuestion`](../ma-nguon/ai/viet-cau.md#generalquestionjava) | [kỹ hơn](#text-block) |

## 2. Java nâng cao

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| Heap và stack | Kho chung của mọi luồng, và ngăn riêng của từng luồng | [`MemoryGuard`](../ma-nguon/operations/theo-doi.md#memoryguardjava) | [Trang 2, mục 1](02-java-nang-cao.md#1-bộ-nhớ-của-một-chương-trình-java) |
| Garbage collector | Người dọn những đối tượng không ai còn cầm |  | [Trang 2, mục 1](02-java-nang-cao.md#1-bộ-nhớ-của-một-chương-trình-java) |
| Bộ nhớ ngoài heap | Phần do thư viện C++ giữ, Java không tự dọn | [`StoreEngine`](../ma-nguon/store/kho.md#storeenginejava) | [Trang 2, mục 1](02-java-nang-cao.md#1-bộ-nhớ-của-một-chương-trình-java) |
| Luồng (thread) | Một người thợ làm việc từ trên xuống dưới | [`ParallelExecutor`](../ma-nguon/execution/hop-dong.md#parallelexecutorjava) | [Trang 2, mục 7](02-java-nang-cao.md#7-luồng-thường-bể-luồng-và-luồng-ảo) |
| Race condition | Hai luồng cùng đọc rồi cùng ghi, mất một lần ghi | [`ElementLocks`](../ma-nguon/graphdata/ghi.md#elementlocksjava) | [Trang 2, mục 2](02-java-nang-cao.md#2-hai-luồng-giẫm-chân-nhau) |
| Atomic | Đọc, đổi, ghi thành một động tác không ai chen vào được | [`ExecutionBudget`](../ma-nguon/execution/hop-dong.md#executionbudgetjava) | [Trang 2, mục 2](02-java-nang-cao.md#2-hai-luồng-giẫm-chân-nhau) |
| `volatile` | Ghi ở luồng này thì luồng kia thấy ngay | [`Leadership`](../ma-nguon/cluster/raft.md#leadershipjava) | [Trang 2, mục 3](02-java-nang-cao.md#3-volatile-nhìn-thấy-thay-đổi-của-người-khác) |
| Happens-before | Luật nói khi nào một luồng chắc chắn thấy việc luồng khác đã làm | [`AlgorithmRun`](../ma-nguon/algorithm/may-toan-do-thi.md#algorithmrunjava) | [kỹ hơn](#happens-before) |
| `ConcurrentHashMap` | Bảng tra nhiều luồng dùng chung được | [`KnownGraphs`](../ma-nguon/catalog/dich-vu.md#knowngraphsjava) | [Trang 2, mục 4](02-java-nang-cao.md#4-bài-toán-lớn-nhớ-sẵn-mà-không-trả-bản-cũ) |
| Khóa (lock) | Mỗi lúc chỉ một người vào phòng | [`WriteBehind`](../ma-nguon/shared/chung.md#writebehindjava) | [Trang 2, mục 5](02-java-nang-cao.md#5-khóa) |
| Khóa đọc ghi | Nhiều người đọc cùng lúc, người ghi thì phải một mình | [`GraphStore`](../ma-nguon/store/kho.md#graphstorejava) | [Trang 2, mục 5](02-java-nang-cao.md#5-khóa) |
| Deadlock | Hai người giữ hai chìa, mỗi người chờ chìa của người kia | [`ElementLocks`](../ma-nguon/graphdata/ghi.md#elementlocksjava) | [Trang 2, mục 6](02-java-nang-cao.md#6-khóa-chéo-deadlock) |
| Bể luồng (thread pool) | Một đội thợ có sẵn, việc tới thì giao | [`TaskRunner`](../ma-nguon/task/tac-vu.md#taskrunnerjava) | [Trang 2, mục 7](02-java-nang-cao.md#7-luồng-thường-bể-luồng-và-luồng-ảo) |
| Luồng ảo | Luồng rẻ tới mức mỗi yêu cầu một luồng cũng được | [`ExecutionEngine`](../ma-nguon/execution/chay.md#executionenginejava) | [Trang 2, mục 7](02-java-nang-cao.md#7-luồng-thường-bể-luồng-và-luồng-ảo) |
| Semaphore | Bãi xe có số chỗ, hết chỗ thì chờ | [`AiGateway`](../ma-nguon/ai/cai-dat.md#aigatewayjava), [`HelperThreadPool`](../ma-nguon/execution/chay.md#helperthreadpooljava) | [Trang 2, mục 7](02-java-nang-cao.md#7-luồng-thường-bể-luồng-và-luồng-ảo) |
| `CompletableFuture` | Phiếu hẹn: kết quả sẽ có sau | [`RaftCluster`](../ma-nguon/cluster/raft.md#raftclusterjava) | [Trang 2, mục 8](02-java-nang-cao.md#8-chờ-kết-quả-future-và-completablefuture) |
| Hủy hợp tác | Xin dừng, người làm tự kiểm rồi tự dừng | [`ExecutionBudget`](../ma-nguon/execution/hop-dong.md#executionbudgetjava) | [Trang 2, mục 9](02-java-nang-cao.md#9-hủy-một-việc-đang-chạy) |
| `ThreadLocal` | Ngăn kéo riêng của mỗi luồng | [`CurrentUser`](../ma-nguon/auth/hop-dong.md#currentuserjava) | [kỹ hơn](#threadlocal) |
| Trần bộ nhớ | Đếm trước khi giữ, quá thì từ chối tử tế | [`MemoryGuard`](../ma-nguon/operations/theo-doi.md#memoryguardjava) | [Trang 2, mục 10](02-java-nang-cao.md#10-khi-sắp-hết-bộ-nhớ) |
| Annotation | Tờ giấy dán lên lớp, hàm; tự nó không làm gì | [`Allow`](../ma-nguon/auth/hop-dong.md#allowjava) | [Trang 2, mục 11](02-java-nang-cao.md#11-chú-thích-annotation-và-phản-xạ-reflection) |
| Reflection | Chương trình đọc và gọi chính mình bằng tên | [`AuditInterceptor`](../ma-nguon/operations/nhat-ky.md#auditinterceptorjava) | [Trang 2, mục 11](02-java-nang-cao.md#11-chú-thích-annotation-và-phản-xạ-reflection) |
| Proxy | Người đứng thay, làm thêm việc trước và sau hàm thật | [`AllowedAddressRepository`](../ma-nguon/auth/luat-va-bang.md#allowedaddressrepositoryjava) | [Trang 2, mục 11](02-java-nang-cao.md#11-chú-thích-annotation-và-phản-xạ-reflection) |
| JNI | Cầu nối Java với mã C++ | [`StoreEngine`](../ma-nguon/store/kho.md#storeenginejava) | [Trang 2, mục 12](02-java-nang-cao.md#12-jni-khi-java-gọi-c) |

## 3. Hệ sinh thái Spring

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| IoC | Khung tạo đối tượng và gọi mã của bạn, không phải ngược lại | [`GraphService`](../ma-nguon/catalog/dich-vu.md#graphservicejava) | [Trang 3, mục 1](03-spring.md#1-ioc-và-di-spring-tạo-đối-tượng-hộ-bạn) |
| Dependency Injection | Cần ai thì khai trong hàm tạo, Spring đưa tới | [`GraphService`](../ma-nguon/catalog/dich-vu.md#graphservicejava) | [Trang 3, mục 1](03-spring.md#1-ioc-và-di-spring-tạo-đối-tượng-hộ-bạn) |
| Bean | Đối tượng do Spring giữ, thường chỉ có một | [`SecurityConfig`](../ma-nguon/auth/api-va-bao-ve.md#securityconfigjava) | [Trang 3, mục 1](03-spring.md#1-ioc-và-di-spring-tạo-đối-tượng-hộ-bạn) |
| Component scan | Đi khắp các gói tìm lớp có dán nhãn | [`SecurityConfig`](../ma-nguon/auth/api-va-bao-ve.md#securityconfigjava) | [Trang 3, mục 2](03-spring.md#2-spring-tìm-thấy-các-lớp-bằng-cách-nào) |
| Auto-configuration | Thấy thư viện nào thì dựng sẵn phần của thư viện đó |  | [Trang 3, mục 3](03-spring.md#3-spring-boot-thêm-gì-vào-spring-framework) |
| Cấu hình có kiểu | `application.properties` thành record, sai là không khởi động | [`QueryLimits`](../ma-nguon/execution/chay.md#querylimitsjava), [`StoreProperties`](../ma-nguon/store/kho.md#storepropertiesjava) | [Trang 3, mục 3](03-spring.md#3-spring-boot-thêm-gì-vào-spring-framework) |
| Bật tắt bean theo điều kiện | Lớp chỉ có mặt khi cài đặt cho phép | [`SingleServer`](../ma-nguon/cluster/mot-may.md#singleserverjava), [`RaftCluster`](../ma-nguon/cluster/raft.md#raftclusterjava) | [Trang 3, mục 3](03-spring.md#3-spring-boot-thêm-gì-vào-spring-framework) |
| Spring MVC | Nối một địa chỉ web với một hàm Java | [`GraphController`](../ma-nguon/catalog/dich-vu.md#graphcontrollerjava) | [Trang 3, mục 4](03-spring.md#4-spring-mvc-từ-địa-chỉ-web-tới-phương-thức-java) |
| DTO | Lớp chở dữ liệu vào ra, tách khỏi lớp nghiệp vụ | [`VertexRequest`](../ma-nguon/graphdata/dich-vu.md#vertexrequestjava) | [kỹ hơn](#dto-và-kiểm-dữ-liệu-vào) |
| Kiểm dữ liệu vào | Chặn giá trị sai ngay ở cửa | [`DomainException`](../ma-nguon/shared/chung.md#domainexceptionjava) | [kỹ hơn](#dto-và-kiểm-dữ-liệu-vào) |
| Đổi JSON | Jackson đổi chữ thành đối tượng và ngược lại | [`GraphJson`](../ma-nguon/graphdata/kieu.md#graphjsonjava) | [Trang 3, mục 5](03-spring.md#5-json-phong-bì-và-lỗi) |
| Bọc câu trả lời | Mọi câu trả lời có cùng một khuôn | [`EnvelopeAdvice`](../ma-nguon/web/http.md#envelopeadvicejava) | [Trang 3, mục 5](03-spring.md#5-json-phong-bì-và-lỗi) |
| Bắt lỗi tập trung | Một chỗ duy nhất đổi lỗi thành mã HTTP và câu tiếng Việt | [`ApiErrors`](../ma-nguon/web/http.md#apierrorsjava) | [Trang 3, mục 5](03-spring.md#5-json-phong-bì-và-lỗi) |
| Filter và interceptor | Trạm gác trước khi yêu cầu tới controller | [`AccessFilter`](../ma-nguon/auth/api-va-bao-ve.md#accessfilterjava), [`AuditInterceptor`](../ma-nguon/operations/nhat-ky.md#auditinterceptorjava) | [kỹ hơn](#filter-và-interceptor) |
| Spring Security | Chuỗi cửa kiểm tra danh tính và quyền | [`SecurityConfig`](../ma-nguon/auth/api-va-bao-ve.md#securityconfigjava) | [Trang 3, mục 6](03-spring.md#6-spring-security-hai-lớp-canh-cửa) |
| Quyền trên từng hàm | `@PreAuthorize` gọi một câu hỏi có hoặc không | [`Allow`](../ma-nguon/auth/hop-dong.md#allowjava), [`PermissionService`](../ma-nguon/auth/hop-dong.md#permissionservicejava) | [Trang 3, mục 6](03-spring.md#6-spring-security-hai-lớp-canh-cửa) |
| Spring Session | Để phiên đăng nhập trong Redis, máy nào cũng đọc được | [`SessionService`](../ma-nguon/auth/dich-vu.md#sessionservicejava) | [Trang 12, mục 3](12-web-va-bao-mat.md#3-cookie-và-phiên-cho-http-một-trí-nhớ) |
| Giao dịch khai báo | `@Transactional`: được hết hoặc không được gì | [`RoleService`](../ma-nguon/auth/dich-vu.md#roleservicejava) | [Trang 3, mục 7](03-spring.md#7-giao-dịch-được-hết-hoặc-không-được-gì) |
| Giao dịch bằng mã | `TransactionTemplate` khi cần chọn đúng đoạn | [`BackupService`](../ma-nguon/operations/sao-luu.md#backupservicejava) | [kỹ hơn](#giao-dịch-bằng-mã-và-bẫy-tự-gọi) |
| Bẫy tự gọi | Gọi hàm của chính mình thì không đi qua proxy | [`BackupService`](../ma-nguon/operations/sao-luu.md#backupservicejava) | [kỹ hơn](#giao-dịch-bằng-mã-và-bẫy-tự-gọi) |
| Spring Data JDBC | Interface có tên hàm, Spring tự viết phần thực hiện | [`AccountRepository`](../ma-nguon/auth/luat-va-bang.md#accountrepositoryjava) | [Trang 3, mục 8](03-spring.md#8-spring-data-jdbc-và-flyway) |
| Flyway | Lịch sử thay đổi bảng, chạy theo số thứ tự | [Các bảng SQL](../ma-nguon/sql.md) | [Trang 3, mục 8](03-spring.md#8-spring-data-jdbc-và-flyway) |
| Sự kiện trong ứng dụng | Báo tin mà không cần biết ai nghe | [`GraphCreated`](../ma-nguon/catalog/hop-dong.md#graphcreatedjava) | [Trang 3, mục 9](03-spring.md#9-sự-kiện-báo-tin-mà-không-cần-biết-ai-nghe) |
| Nghe sau khi commit | Chỉ hành động khi giao dịch đã chắc chắn xong | [`TaskRunner`](../ma-nguon/task/tac-vu.md#taskrunnerjava) | [Trang 3, mục 9](03-spring.md#9-sự-kiện-báo-tin-mà-không-cần-biết-ai-nghe) |
| Hẹn giờ | Việc tự chạy đều đặn hoặc theo lịch | [`ExpirationSweeper`](../ma-nguon/graphdata/bao-tri.md#expirationsweeperjava), [`Cron`](../ma-nguon/shared/chung.md#cronjava) | [Trang 3, mục 10](03-spring.md#10-hẹn-giờ) |
| Actuator | Cửa sổ nhìn vào sức khỏe và số liệu | [`ClusterHealth`](../ma-nguon/cluster/chuyen-tiep.md#clusterhealthjava) | [Trang 3, mục 11](03-spring.md#11-actuator-và-phần-còn-lại-của-hệ-sinh-thái) |
| Spring Modulith | Kiểm ranh giới giữa các module ngay trong bài kiểm thử | [`ModuleTest`](../ma-nguon/kiem-thu.md) | [Trang 11, mục 7](11-kiem-thu-van-hanh.md#7-kiểm-thử-cả-kiến-trúc) |
| Spring Kafka | Gửi và nhận tin Kafka theo kiểu Spring | [`ChangeSender`](../ma-nguon/ingest/ra-ngoai.md#changesenderjava) | [Trang 9, mục 8](09-du-lieu.md#8-kafka-trong-năm-phút) |
| Spring AI | Một cách gọi chung cho nhiều hãng mô hình | [`ModelFactory`](../ma-nguon/ai/cai-dat.md#modelfactoryjava) | [Trang 10, mục 2](10-ai.md#2-gọi-mô-hình-bằng-spring-ai) |

## 4. Kiến trúc phần mềm

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| Gắn kết và ràng buộc | Cùng việc thì ở gần nhau; khác việc thì ít dính nhau | [Bản đồ mã nguồn](../ma-nguon/ban-do.md) | [Trang 4, mục 1](04-thiet-ke.md#1-hai-từ-cần-nhớ-gắn-kết-và-ràng-buộc) |
| Một trách nhiệm (S) | Một lớp chỉ có một lý do để sửa | [`ExpirationPolicy`](../ma-nguon/graphdata/ghi.md#expirationpolicyjava) | [Trang 4, mục 2](04-thiet-ke.md#2-solid-qua-năm-chỗ-có-thật) |
| Mở để thêm, đóng để sửa (O) | Thêm định dạng mới mà không đụng mã cũ | [`RowReader`](../ma-nguon/ingest/dinh-dang.md#rowreaderjava) | [Trang 4, mục 2](04-thiet-ke.md#2-solid-qua-năm-chỗ-có-thật) |
| Thay thế được (L) | Lớp con dùng ở đâu cũng đúng lời hứa của lớp cha | [`Cluster`](../ma-nguon/cluster/mot-may.md#clusterjava) | [Trang 4, mục 2](04-thiet-ke.md#2-solid-qua-năm-chỗ-có-thật) |
| Interface nhỏ (I) | Đừng bắt người dùng biết những hàm họ không cần | [`GraphReadSession`](../ma-nguon/graphdata/hop-dong.md#graphreadsessionjava) | [Trang 4, mục 2](04-thiet-ke.md#2-solid-qua-năm-chỗ-có-thật) |
| Phụ thuộc vào lời hứa (D) | Lớp trên định nghĩa interface, lớp dưới làm theo | [`ChangeLog`](../ma-nguon/store/byte-va-nhat-ky.md#changelogjava) | [Trang 4, mục 2](04-thiet-ke.md#2-solid-qua-năm-chỗ-có-thật) |
| Strategy | Nhiều cách làm, chọn một lúc chạy | [`RowReader`](../ma-nguon/ingest/dinh-dang.md#rowreaderjava) | [Trang 4, mục 3](04-thiet-ke.md#3-mẫu-thiết-kế-gặp-ở-đâu-trong-dự-án) |
| Adapter | Bọc đồ của người khác thành ổ cắm của mình | [`GremlinGraph`](../ma-nguon/query/gremlin.md#gremlingraphjava) | [Trang 4, mục 3](04-thiet-ke.md#3-mẫu-thiết-kế-gặp-ở-đâu-trong-dự-án) |
| Factory | Một chỗ chuyên quyết định tạo lớp nào | [`Format`](../ma-nguon/ingest/dinh-dang.md#formatjava) | [kỹ hơn](#factory-và-visitor) |
| Observer | Ai quan tâm thì đăng ký nghe | [`SchemaChangeListener`](../ma-nguon/graphdata/bao-tri.md#schemachangelistenerjava) | [Trang 4, mục 3](04-thiet-ke.md#3-mẫu-thiết-kế-gặp-ở-đâu-trong-dự-án) |
| Repository | Giấu câu SQL sau một interface nói tiếng nghiệp vụ | [`GraphRepository`](../ma-nguon/catalog/luat-va-bang.md#graphrepositoryjava) | [Trang 4, mục 3](04-thiet-ke.md#3-mẫu-thiết-kế-gặp-ở-đâu-trong-dự-án) |
| Visitor bằng `switch` | Đi trên cây, mỗi loại nút làm một việc | [`Evaluator`](../ma-nguon/query/gia-tri.md#evaluatorjava) | [kỹ hơn](#factory-và-visitor) |
| Command | Gói một thay đổi thành đối tượng để gửi đi, làm lại | [`Change`](../ma-nguon/store/byte-va-nhat-ky.md#changejava) | [Trang 4, mục 3](04-thiet-ke.md#3-mẫu-thiết-kế-gặp-ở-đâu-trong-dự-án) |
| DDD | Chia phần mềm theo ngôn ngữ của nghiệp vụ, không theo kỹ thuật | [Kiến trúc source](../source.md) | [kỹ hơn](#ddd) |
| Bounded context | Ranh giới mà trong đó một từ chỉ có một nghĩa | [`GraphCatalog`](../ma-nguon/catalog/hop-dong.md#graphcatalogjava) | [Trang 4, mục 4](04-thiet-ke.md#4-chia-miền-mỗi-miền-một-thứ-tiếng) |
| Domain model | Luật nghiệp vụ nằm trong lớp Java thuần, không dính web hay SQL | [`SchemaDraft`](../ma-nguon/schema/luat.md#schemadraftjava), [`ProposalMerger`](../ma-nguon/ai/rut-trich.md#proposalmergerjava) | [Trang 4, mục 4](04-thiet-ke.md#4-chia-miền-mỗi-miền-một-thứ-tiếng) |
| Modular Monolith | Một chương trình, bên trong chia phòng có cửa rõ ràng | [`ModuleTest`](../ma-nguon/kiem-thu.md) | [Trang 4, mục 4](04-thiet-ke.md#4-chia-miền-mỗi-miền-một-thứ-tiếng) |
| Kiến trúc phân tầng | Web gọi nghiệp vụ, nghiệp vụ gọi lưu trữ, không đi tắt | [`GraphController`](../ma-nguon/catalog/dich-vu.md#graphcontrollerjava) | [Trang 4, mục 4](04-thiet-ke.md#4-chia-miền-mỗi-miền-một-thứ-tiếng) |
| Hexagonal | Lõi ở giữa; web, SQL, Kafka là phích cắm bên ngoài | [`ChangeLog`](../ma-nguon/store/byte-va-nhat-ky.md#changelogjava) | [Trang 4, mục 6](04-thiet-ke.md#6-hexagonal-lõi-ở-giữa-công-nghệ-ở-ngoài) |
| Cấm gọi vòng | A gọi B, B gọi A thì không tách ra được nữa | [`ModuleTest`](../ma-nguon/kiem-thu.md) | [Trang 4, mục 5](04-thiet-ke.md#5-vì-sao-cấm-gọi-vòng) |
| Microservices | Mỗi miền một chương trình riêng; được độc lập, mất đơn giản |  | [Trang 4, mục 7](04-thiet-ke.md#7-một-khối-hay-nhiều-dịch-vụ-nhỏ) |
| Kiến trúc hướng sự kiện | Các phần nói chuyện bằng "đã xảy ra gì" | [`GraphDeleted`](../ma-nguon/catalog/hop-dong.md#graphdeletedjava) | [Trang 3, mục 9](03-spring.md#9-sự-kiện-báo-tin-mà-không-cần-biết-ai-nghe) |
| CQRS | Tách đường ghi khỏi đường đọc | [`GraphReadSession`](../ma-nguon/graphdata/hop-dong.md#graphreadsessionjava), [`GraphWriteSession`](../ma-nguon/graphdata/hop-dong.md#graphwritesessionjava) | [kỹ hơn](#cqrs) |
| API nội bộ | Mỗi module chỉ cho người ngoài thấy gói `api`, `model`, `event` | [`GraphDataService`](../ma-nguon/graphdata/hop-dong.md#graphdataservicejava) | [Trang 4, mục 4](04-thiet-ke.md#4-chia-miền-mỗi-miền-một-thứ-tiếng) |

## 5. Cơ sở dữ liệu

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| Bảng, khóa chính, khóa ngoại | Danh sách có cột, mỗi dòng một mã, dòng này chỉ sang dòng kia | [Các bảng SQL](../ma-nguon/sql.md) | [Trang 5, mục 2](05-luu-tru.md#2-sql-bảng-ràng-buộc-và-chỉ-mục) |
| Ràng buộc | Luật mà cơ sở dữ liệu canh hộ, không ai lách được | [Các bảng SQL](../ma-nguon/sql.md) | [Trang 5, mục 2](05-luu-tru.md#2-sql-bảng-ràng-buộc-và-chỉ-mục) |
| Chuẩn hóa | Mỗi điều chỉ ghi ở một nơi | [Các bảng SQL](../ma-nguon/sql.md) | [kỹ hơn](#chuẩn-hóa-và-b-tree) |
| PostgreSQL và H2 | Cơ sở dữ liệu để dùng thật, và bản nhỏ để chạy thử | [`DatabaseHealth`](../ma-nguon/operations/theo-doi.md#databasehealthjava) | [Trang 5, mục 1](05-luu-tru.md#1-hai-loại-dữ-liệu-hai-loại-kho) |
| Kho khóa giá trị | Một cuốn từ điển khổng lồ xếp theo thứ tự khóa | [`GraphStore`](../ma-nguon/store/kho.md#graphstorejava) | [Trang 5, mục 3](05-luu-tru.md#3-rocksdb-làm-việc-ra-sao) |
| LSM tree | Ghi vào bộ nhớ trước, dồn xuống đĩa theo mẻ, trộn dần | [`StoreEngine`](../ma-nguon/store/kho.md#storeenginejava) | [Trang 5, mục 3](05-luu-tru.md#3-rocksdb-làm-việc-ra-sao); [kỹ hơn](#lsm-tree) |
| B-tree | Cây tìm kiếm trên đĩa, dạng chỉ mục quen thuộc của SQL |  | [kỹ hơn](#chuẩn-hóa-và-b-tree) |
| Nhật ký ghi trước (WAL) | Ghi vào sổ trước khi làm, mất điện thì đọc sổ làm lại | [`StoreEngine`](../ma-nguon/store/kho.md#storeenginejava) | [Trang 5, mục 3](05-luu-tru.md#3-rocksdb-làm-việc-ra-sao) |
| Compaction | Trộn các file cũ, bỏ bản đã xóa | [`GraphStore`](../ma-nguon/store/kho.md#graphstorejava) | [Trang 5, mục 3](05-luu-tru.md#3-rocksdb-làm-việc-ra-sao); [kỹ hơn](#lsm-tree) |
| Bloom filter | Trả lời nhanh "chắc chắn không có", đỡ phải mở file | [`StoreEngine`](../ma-nguon/store/kho.md#storeenginejava) | [Trang 5, mục 3](05-luu-tru.md#3-rocksdb-làm-việc-ra-sao) |
| Block cache | Giữ những khối hay đọc trong bộ nhớ | [`StoreProperties`](../ma-nguon/store/kho.md#storepropertiesjava) | [Trang 5, mục 3](05-luu-tru.md#3-rocksdb-làm-việc-ra-sao) |
| Mã hóa khóa | Thiết kế dãy byte sao cho thứ cần đọc cùng nhau nằm cạnh nhau | [`ElementCodec`](../ma-nguon/graphdata/ma-hoa.md#elementcodecjava) | [Trang 5, mục 4](05-luu-tru.md#4-một-cạnh-thành-những-dòng-nào); [Trang 5, mục 5](05-luu-tru.md#5-đọc-từng-byte-của-cạnh-an--bình) |
| Mã hóa giữ thứ tự | So byte cũng ra đúng thứ tự của số, ngày, chữ | [`ByteWriter`](../ma-nguon/store/byte-va-nhat-ky.md#bytewriterjava) | [Trang 5, mục 6](05-luu-tru.md#6-mẹo-đẹp-để-thứ-tự-byte-là-thứ-tự-giá-trị) |
| Quét theo tiền tố | Đọc liền mạch mọi khóa có cùng phần đầu | [`KeyRangeScan`](../ma-nguon/store/kho.md#keyrangescanjava) | [Trang 5, mục 4](05-luu-tru.md#4-một-cạnh-thành-những-dòng-nào) |
| Chỉ mục phụ | Bảng tra ngược: từ giá trị tới đỉnh | [`IndexMaintainer`](../ma-nguon/graphdata/chi-muc.md#indexmaintainerjava) | [Trang 5, mục 7](05-luu-tru.md#7-chỉ-mục-trong-kho-đồ-thị) |
| Chỉ mục nhiều cột | Danh bạ xếp theo họ rồi tới tên | [`IndexPlanner`](../ma-nguon/graphdata/chi-muc.md#indexplannerjava) | [Trang 5, mục 7](05-luu-tru.md#7-chỉ-mục-trong-kho-đồ-thị) |
| Ràng buộc duy nhất | Hai người không chung một số giấy tờ | [`UniqueConstraintChecker`](../ma-nguon/graphdata/chi-muc.md#uniqueconstraintcheckerjava) | [Trang 5, mục 7](05-luu-tru.md#7-chỉ-mục-trong-kho-đồ-thị) |
| Ảnh chụp (snapshot) | Nhìn dữ liệu đúng như lúc bắt đầu đọc | [`SnapshotReader`](../ma-nguon/store/kho.md#snapshotreaderjava) | [Trang 5, mục 8](05-luu-tru.md#8-ảnh-chụp-đọc-không-cần-chờ-ghi) |
| MVCC | Giữ nhiều phiên bản để người đọc không chờ người ghi | [`SnapshotReader`](../ma-nguon/store/kho.md#snapshotreaderjava) | [Trang 5, mục 8](05-luu-tru.md#8-ảnh-chụp-đọc-không-cần-chờ-ghi); [kỹ hơn](#mvcc) |
| ACID | Trọn vẹn, đúng luật, không giẫm nhau, không mất | [`StoreTransaction`](../ma-nguon/store/kho.md#storetransactionjava) | [Trang 5, mục 9](05-luu-tru.md#9-acid-bốn-lời-hứa-của-giao-dịch) |
| Mức cô lập | Hai giao dịch chạy cùng lúc thấy việc của nhau tới đâu | [`StoreTransaction`](../ma-nguon/store/kho.md#storetransactionjava) | [kỹ hơn](#mức-cô-lập) |
| Khóa bi quan | Giữ dòng trước rồi mới sửa | [`ElementLocks`](../ma-nguon/graphdata/ghi.md#elementlocksjava) | [Trang 5, mục 9](05-luu-tru.md#9-acid-bốn-lời-hứa-của-giao-dịch) |
| Chốt hai pha | Hai kho cùng chuẩn bị xong rồi mới cùng chốt | [`GraphSessions`](../ma-nguon/graphdata/phien.md#graphsessionsjava) | [Trang 5, mục 10](05-luu-tru.md#10-chốt-hai-pha) |
| Hạn dùng (TTL) | Dữ liệu tự hết hạn | [`ExpirationPolicy`](../ma-nguon/graphdata/ghi.md#expirationpolicyjava) | [Trang 5, mục 11](05-luu-tru.md#11-hạn-dùng-dọn-dẹp-và-sao-lưu) |
| Sao lưu và khôi phục | Chụp một bản trọn vẹn trong lúc vẫn có người dùng | [`BackupService`](../ma-nguon/operations/sao-luu.md#backupservicejava) | [Trang 5, mục 11](05-luu-tru.md#11-hạn-dùng-dọn-dẹp-và-sao-lưu) |
| Đọc lười | Chưa ai hỏi tới thì chưa giải mã | [`LazyProperties`](../ma-nguon/graphdata/ma-hoa.md#lazypropertiesjava) | [Trang 5, mục 12](05-luu-tru.md#12-đọc-lười) |
| Phân trang bằng con trỏ | Nhớ chỗ đang đọc, không đếm lại từ đầu | [`CursorPagination`](../ma-nguon/graphdata/doc.md#cursorpaginationjava) | [kỹ hơn](#phân-trang-bằng-con-trỏ) |
| Số liệu thống kê | Đếm sẵn để bộ tối ưu biết bảng nào nhỏ | [`GraphStatistics`](../ma-nguon/graphdata/dich-vu.md#graphstatisticsjava) | [Trang 7, mục 6](07-truy-van.md#6-lập-kế-hoạch-cùng-một-câu-nhanh-chậm-khác-nhau) |

## 6. Lý thuyết đồ thị và mô hình hóa

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| Đỉnh, cạnh, thuộc tính | Vật, mối nối, và những điều ghi trên chúng | [`Vertex`](../ma-nguon/graphdata/kieu.md#vertexjava), [`Edge`](../ma-nguon/graphdata/kieu.md#edgejava) | [Trang 13, mục 1](13-do-thi.md#1-đỉnh-và-cạnh) |
| Đồ thị có hướng | An theo dõi Bình chưa chắc Bình theo dõi An | [`Direction`](../ma-nguon/graphdata/kieu.md#directionjava) | [Trang 13, mục 1](13-do-thi.md#1-đỉnh-và-cạnh) |
| Bậc của đỉnh | Có bao nhiêu mối nối | [`Centrality`](../ma-nguon/algorithm/toan-do-thi.md#centralityjava) | [Trang 13, mục 2](13-do-thi.md#2-mười-từ-phải-thuộc) |
| Đường đi, chu trình | Chuỗi mối nối; chuỗi quay về chỗ cũ | [`Path`](../ma-nguon/query/hop-dong.md#pathjava), [`FilteredPaths`](../ma-nguon/algorithm/duong-di-va-cau-truc.md#filteredpathsjava) | [Trang 13, mục 2](13-do-thi.md#2-mười-từ-phải-thuộc) |
| Thành phần liên thông | Những mảnh rời hẳn nhau | [`Components`](../ma-nguon/algorithm/toan-do-thi.md#componentsjava) | [Trang 13, mục 2](13-do-thi.md#2-mười-từ-phải-thuộc) |
| Đồ thị có trọng số | Mối nối có giá: quãng đường, số tiền | [`WeightedPaths`](../ma-nguon/algorithm/tu-vai-dinh.md#weightedpathsjava) | [Trang 13, mục 2](13-do-thi.md#2-mười-từ-phải-thuộc) |
| DAG, cây, đồ thị hai phía | Những hình dạng có tính chất riêng để tận dụng |  | [Trang 13, mục 3](13-do-thi.md#3-những-hình-dạng-có-tên-riêng) |
| Siêu đỉnh | Vài đỉnh có hàng triệu mối nối, chỗ hay làm chậm | [`AdjacencyReader`](../ma-nguon/graphdata/doc.md#adjacencyreaderjava) | [Trang 13, mục 4](13-do-thi.md#4-hình-dáng-của-mạng-lưới-thật) |
| Danh sách kề, ma trận kề | Hai cách cất: ghi hàng xóm, hay kẻ bảng ô vuông | [`InMemoryGraph`](../ma-nguon/algorithm/may-toan-do-thi.md#inmemorygraphjava) | [Trang 13, mục 5](13-do-thi.md#5-máy-tính-cất-đồ-thị-thế-nào) |
| Property graph | Đỉnh và cạnh đều có loại và thuộc tính | [`Schema`](../ma-nguon/schema/kieu.md#schemajava) | [Trang 13, mục 1](13-do-thi.md#1-đỉnh-và-cạnh) |
| Mô hình hóa | Cái gì thành đỉnh, cái gì thành cạnh, cái gì chỉ là thuộc tính | [`GraphPlanner`](../ma-nguon/ingest/tu-bang.md#graphplannerjava) | [Trang 13, mục 7](13-do-thi.md#7-vẽ-dữ-liệu-thành-đồ-thị) |
| Schema | Khai báo trước loại và kiểu để chặn dữ liệu sai | [`VertexLabel`](../ma-nguon/schema/kieu.md#vertexlabeljava), [`EdgeLabel`](../ma-nguon/schema/kieu.md#edgelabeljava) | [Trang 13, mục 8](13-do-thi.md#8-schema-khai-báo-trước-hay-để-tự-do) |
| Cypher | Vẽ hình cần tìm bằng chữ | [`CypherParser`](../ma-nguon/query/cu-phap.md#cypherparserjava) | [Trang 13, mục 9](13-do-thi.md#9-hỏi-đồ-thị-hai-ngôn-ngữ-ba-kiểu-câu-hỏi) |
| Gremlin | Kể từng bước đi trên đồ thị | [`GremlinEngine`](../ma-nguon/query/gremlin.md#gremlinenginejava) | [Trang 13, mục 9](13-do-thi.md#9-hỏi-đồ-thị-hai-ngôn-ngữ-ba-kiểu-câu-hỏi) |

## 7. Cấu trúc dữ liệu và thuật toán

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| O lớn | Dữ liệu gấp đôi thì thời gian gấp mấy |  | [Trang 6, mục 1](06-thuat-toan.md#1-đo-độ-nhanh-o-lớn-là-gì) |
| CSR | Dồn mọi mối nối vào hai mảng số liền nhau | [`InMemoryGraph`](../ma-nguon/algorithm/may-toan-do-thi.md#inmemorygraphjava) | [Trang 6, mục 2](06-thuat-toan.md#2-cất-đồ-thị-trong-bộ-nhớ-csr) |
| BFS | Loang từng vòng, tới trước là gần nhất | [`GraphWalker`](../ma-nguon/algorithm/may-duyet.md#graphwalkerjava) | [Trang 6, mục 3](06-thuat-toan.md#3-bfs-loang-ra-từng-vòng) |
| BFS hai đầu | Loang từ cả hai phía, gặp nhau ở giữa | [`ShortestPaths`](../ma-nguon/execution/hop-dong.md#shortestpathsjava) | [Trang 6, mục 4](06-thuat-toan.md#4-bfs-từ-hai-đầu) |
| DFS | Đi tới cùng rồi mới quay lại | [`CutPoints`](../ma-nguon/algorithm/toan-do-thi.md#cutpointsjava) | [kỹ hơn](#dfs) |
| Dijkstra | Luôn đi tiếp từ chỗ rẻ nhất đã biết | [`WeightedPaths`](../ma-nguon/algorithm/tu-vai-dinh.md#weightedpathsjava) | [Trang 6, mục 5](06-thuat-toan.md#5-dijkstra-khi-mỗi-bước-tốn-khác-nhau) |
| Hàng đợi ưu tiên (heap) | Lấy ra thứ nhỏ nhất rất nhanh | [`WeightedPaths`](../ma-nguon/algorithm/tu-vai-dinh.md#weightedpathsjava) | [Trang 6, mục 5](06-thuat-toan.md#5-dijkstra-khi-mỗi-bước-tốn-khác-nhau) |
| PageRank | Quan trọng là được người quan trọng trỏ tới | [`PageRank`](../ma-nguon/algorithm/toan-do-thi.md#pagerankjava) | [Trang 6, mục 6](06-thuat-toan.md#6-pagerank-ai-quan-trọng) |
| PageRank cá nhân | Quan trọng đối với riêng một người | [`PageRank`](../ma-nguon/algorithm/toan-do-thi.md#pagerankjava), [`PersonalizedRanking`](../ma-nguon/algorithm/tu-vai-dinh.md#personalizedrankingjava) | [Trang 6, mục 6](06-thuat-toan.md#6-pagerank-ai-quan-trọng) |
| HITS | Hai điểm: nguồn tốt, và người chỉ đường tốt | [`PageRank`](../ma-nguon/algorithm/toan-do-thi.md#pagerankjava) | [Trang 6, mục 6](06-thuat-toan.md#6-pagerank-ai-quan-trọng) |
| Độ trung tâm | Nhiều cách định nghĩa "ở giữa": bậc, gần, bắc cầu | [`Centrality`](../ma-nguon/algorithm/toan-do-thi.md#centralityjava) | [Trang 13, mục 10](13-do-thi.md#10-từ-vựng-về-quan-trọng-và-nhóm) |
| Union-find | Hai người có cùng nhóm không, trả lời gần như tức thì | [`Components`](../ma-nguon/algorithm/toan-do-thi.md#componentsjava) | [Trang 6, mục 7](06-thuat-toan.md#7-tìm-cụm) |
| Lan nhãn | Theo nhãn của số đông hàng xóm | [`LabelPropagation`](../ma-nguon/algorithm/toan-do-thi.md#labelpropagationjava) | [Trang 6, mục 7](06-thuat-toan.md#7-tìm-cụm) |
| Louvain và Leiden | Dời từng người sang nhóm hợp hơn, rồi gộp nhóm | [`Louvain`](../ma-nguon/algorithm/toan-do-thi.md#louvainjava) | [Trang 6, mục 9](06-thuat-toan.md#9-louvain-và-leiden-chia-hội) |
| Đếm tam giác | Bạn của bạn cũng là bạn, bao nhiêu lần | [`Triangles`](../ma-nguon/algorithm/toan-do-thi.md#trianglesjava) | [Trang 6, mục 8](06-thuat-toan.md#8-tam-giác-hàng-xóm-chung-độ-giống-nhau) |
| k-core | Lột dần những người ít mối nối, còn lại phần lõi | [`Triangles`](../ma-nguon/algorithm/toan-do-thi.md#trianglesjava) | [Trang 13, mục 10](13-do-thi.md#10-từ-vựng-về-quan-trọng-và-nhóm) |
| Hàng xóm chung | Quen chung càng nhiều càng dễ quen nhau | [`CommonNeighbors`](../ma-nguon/algorithm/tu-vai-dinh.md#commonneighborsjava) | [Trang 6, mục 8](06-thuat-toan.md#8-tam-giác-hàng-xóm-chung-độ-giống-nhau) |
| Jaccard, Adamic-Adar | Chấm điểm giống nhau từ hàng xóm chung | [`CommonNeighbors`](../ma-nguon/algorithm/tu-vai-dinh.md#commonneighborsjava) | [Trang 6, mục 8](06-thuat-toan.md#8-tam-giác-hàng-xóm-chung-độ-giống-nhau) |
| Cây khung nhỏ nhất | Nối mọi nơi với tổng chi phí ít nhất | [`SpanningTree`](../ma-nguon/algorithm/duong-di-va-cau-truc.md#spanningtreejava) | [Trang 6, mục 10](06-thuat-toan.md#10-cây-khung-và-vòng) |
| Tìm chu trình | Tiền đi một vòng rồi về chỗ cũ | [`FilteredPaths`](../ma-nguon/algorithm/duong-di-va-cau-truc.md#filteredpathsjava), [`RingsAndRays`](../ma-nguon/algorithm/tu-vai-dinh.md#ringsandraysjava) | [Trang 6, mục 10](06-thuat-toan.md#10-cây-khung-và-vòng); [kỹ hơn](#dfs) |
| Khớp hình con | Tìm mọi chỗ có hình dạng giống mẫu | [`SubgraphMatch`](../ma-nguon/algorithm/duong-di-va-cau-truc.md#subgraphmatchjava) | [kỹ hơn](#khớp-hình-con) |
| Khớp và cầu | Bỏ một đỉnh hay một cạnh thì mạng đứt đôi | [`CutPoints`](../ma-nguon/algorithm/toan-do-thi.md#cutpointsjava) | [kỹ hơn](#khớp-và-cầu) |
| Bước đi ngẫu nhiên | Lang thang trên đồ thị để lấy mẫu | [`RandomWalks`](../ma-nguon/algorithm/duong-di-va-cau-truc.md#randomwalksjava) | [kỹ hơn](#bước-đi-ngẫu-nhiên) |
| Vector của đỉnh (FastRP) | Mỗi người thành một dãy số, giống nhau thì dãy số gần nhau | [`FastRp`](../ma-nguon/algorithm/giong-nhau.md#fastrpjava) | [kỹ hơn](#fastrp) |
| Tính song song ổn định | Nhiều lõi cùng tính mà đáp án không đổi | [`AlgorithmRun`](../ma-nguon/algorithm/may-toan-do-thi.md#algorithmrunjava) | [Trang 6, mục 11](06-thuat-toan.md#11-chia-việc-cho-nhiều-lõi-mà-đáp-án-không-đổi) |
| Top-K | Giữ K thứ tốt nhất mà không cần sắp cả đống | [`SimilarService`](../ma-nguon/algorithm/dich-vu.md#similarservicejava) | [Trang 6, mục 14](06-thuat-toan.md#14-chọn-cấu-trúc-dữ-liệu) |
| Tập bit | Mỗi đỉnh một bit "đã qua chưa" | [`AlgorithmRun`](../ma-nguon/algorithm/may-toan-do-thi.md#algorithmrunjava) | [Trang 6, mục 14](06-thuat-toan.md#14-chọn-cấu-trúc-dữ-liệu) |

## 8. Bộ máy ngôn ngữ

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| Tách từ (lexer) | Cắt dòng chữ thành từng mẩu có nghĩa | [`Token`](../ma-nguon/query/cu-phap.md#tokenjava) | [Trang 7, mục 1](07-truy-van.md#1-tách-từ) |
| Cây cú pháp | Câu hỏi thành cây có gốc có nhánh | [`Expr`](../ma-nguon/query/cu-phap.md#exprjava), [`Clause`](../ma-nguon/query/cu-phap.md#clausejava) | [Trang 7, mục 2](07-truy-van.md#2-cây-cú-pháp) |
| Phân tích đệ quy | Mỗi quy tắc ngữ pháp một hàm | [`CypherParser`](../ma-nguon/query/cu-phap.md#cypherparserjava) | [Trang 7, mục 3](07-truy-van.md#3-phân-tích-cú-pháp-mỗi-quy-tắc-một-hàm) |
| Độ ưu tiên phép tính | Nhân trước cộng sau, bằng cách xếp tầng các hàm | [`CypherParser`](../ma-nguon/query/cu-phap.md#cypherparserjava) | [Trang 7, mục 3](07-truy-van.md#3-phân-tích-cú-pháp-mỗi-quy-tắc-một-hàm) |
| Logic ba giá trị | Đúng, sai, và không biết | [`Evaluator`](../ma-nguon/query/gia-tri.md#evaluatorjava) | [Trang 7, mục 4](07-truy-van.md#4-logic-ba-giá-trị) |
| Kiểm nghĩa | Đúng ngữ pháp chưa đủ, tên biến phải có thật | [`SemanticChecker`](../ma-nguon/query/cu-phap.md#semanticcheckerjava) | [Trang 7, mục 5](07-truy-van.md#5-kiểm-tra-nghĩa) |
| Kế hoạch chạy | Bắt đầu từ đâu, đi theo thứ tự nào | [`Planner`](../ma-nguon/query/ke-hoach.md#plannerjava), [`MatchPlan`](../ma-nguon/query/ke-hoach.md#matchplanjava) | [Trang 7, mục 6](07-truy-van.md#6-lập-kế-hoạch-cùng-một-câu-nhanh-chậm-khác-nhau) |
| Tối ưu theo chi phí | Ước lượng số dòng rồi chọn cách rẻ nhất | [`LabelSizes`](../ma-nguon/query/ke-hoach.md#labelsizesjava) | [Trang 7, mục 6](07-truy-van.md#6-lập-kế-hoạch-cùng-một-câu-nhanh-chậm-khác-nhau) |
| Chọn chỉ mục | Điều kiện nào dùng được chỉ mục nào | [`IndexPlanner`](../ma-nguon/graphdata/chi-muc.md#indexplannerjava) | [Trang 7, mục 6](07-truy-van.md#6-lập-kế-hoạch-cùng-một-câu-nhanh-chậm-khác-nhau) |
| Gợi ý chỉ mục | Nhìn câu chậm, đề nghị chỉ mục nên có | [`IndexAdvisor`](../ma-nguon/query/ke-hoach.md#indexadvisorjava) | [Trang 7, mục 6](07-truy-van.md#6-lập-kế-hoạch-cùng-một-câu-nhanh-chậm-khác-nhau) |
| Chạy theo dòng chảy | Dòng nào xong đi tiếp luôn, không gom hết vào bộ nhớ | [`RowConsumer`](../ma-nguon/query/chay.md#rowconsumerjava) | [Trang 7, mục 7](07-truy-van.md#7-chạy-dây-chuyền-các-nơi-nhận) |
| `EXPLAIN` và `PROFILE` | Xem kế hoạch, và xem số thật sau khi chạy | [`ProfileMeter`](../ma-nguon/query/ke-hoach.md#profilemeterjava) | [Trang 7, mục 8](07-truy-van.md#8-đo-thật-profile) |
| Tham số | Tách dữ liệu khỏi câu lệnh | [`Query`](../ma-nguon/query/hop-dong.md#queryjava) | [Trang 12, mục 9](12-web-va-bao-mat.md#9-năm-kiểu-tấn-công-nên-thuộc) |
| Ngân sách truy vấn | Trần thời gian, số lần đọc, bộ nhớ của một câu | [`QueryLimits`](../ma-nguon/execution/chay.md#querylimitsjava) | [Trang 7, mục 9](07-truy-van.md#9-giới-hạn-một-câu-không-được-giết-cả-máy-chủ) |
| Một câu nhiều lõi | Chia điểm bắt đầu cho nhiều thợ | [`ParallelSegment`](../ma-nguon/query/chay.md#parallelsegmentjava), [`ParallelExecutor`](../ma-nguon/execution/hop-dong.md#parallelexecutorjava) | [Trang 7, mục 10](07-truy-van.md#10-nhiều-lõi-cùng-chạy-một-câu) |

## 9. Hệ phân tán

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| Hỏng một phần | Máy kia chết hay chỉ chậm, không thể biết chắc | [`Leadership`](../ma-nguon/cluster/raft.md#leadershipjava) | [Trang 8, mục 1](08-phan-tan.md#1-cái-khó-gốc-im-lặng-có-hai-nghĩa) |
| Máy trạng thái sao chép | Cùng xuất phát, cùng làm theo một cuốn sổ, thì ra cùng kết quả | [`StoreStateMachine`](../ma-nguon/cluster/raft.md#storestatemachinejava) | [Trang 8, mục 2](08-phan-tan.md#2-ý-chính-một-cuốn-sổ-chung) |
| Raft | Cách để nhiều máy đồng ý về một cuốn sổ | [`RaftNode`](../ma-nguon/cluster/raft.md#raftnodejava) | [Trang 8, mục 3](08-phan-tan.md#3-raft-thống-nhất-cuốn-sổ-bằng-số-đông) |
| Bầu máy chính | Máy nào được quá nửa phiếu thì làm chính | [`RaftNode`](../ma-nguon/cluster/raft.md#raftnodejava) | [Trang 8, mục 3](08-phan-tan.md#3-raft-thống-nhất-cuốn-sổ-bằng-số-đông) |
| Đa số (quorum) | Hai nhóm quá nửa luôn có người chung | [`RaftNode`](../ma-nguon/cluster/raft.md#raftnodejava) | [Trang 8, mục 3](08-phan-tan.md#3-raft-thống-nhất-cuốn-sổ-bằng-số-đông) |
| Sao chép đồng bộ | Đa số chép xong mới báo thành công | [`RaftCluster`](../ma-nguon/cluster/raft.md#raftclusterjava) | [Trang 8, mục 4](08-phan-tan.md#4-đường-đi-của-một-lần-ghi) |
| Idempotent | Làm hai lần cũng như một | [`Replica`](../ma-nguon/store/kho.md#replicajava) | [Trang 8, mục 5](08-phan-tan.md#5-làm-lại-mà-không-sao) |
| Fencing | Máy chính cũ tỉnh dậy cũng không ghi được nữa | [`SqlFence`](../ma-nguon/cluster/raft.md#sqlfencejava) | [Trang 8, mục 7](08-phan-tan.md#7-chặn-máy-chính-cũ-fencing) |
| Đọc nhất quán | Đọc xong phải chắc mình vẫn là máy chính | [`Leadership`](../ma-nguon/cluster/raft.md#leadershipjava) | [Trang 8, mục 8](08-phan-tan.md#8-đọc-cũng-phải-cẩn-thận) |
| Failover | Đổi máy chính mà người dùng chỉ thấy chậm một nhịp | [`LeadershipTaken`](../ma-nguon/cluster/mot-may.md#leadershiptakenjava) | [Trang 8, mục 9](08-phan-tan.md#9-nhận-vai-và-thôi-vai) |
| Chuyển tiếp yêu cầu | Hỏi máy phụ thì nó hỏi hộ máy chính | [`Forwarder`](../ma-nguon/cluster/chuyen-tiep.md#forwarderjava) | [Trang 8, mục 10](08-phan-tan.md#10-người-dùng-thấy-gì-khi-đổi-máy-chính) |
| Chép trọn bản | Tụt quá xa thì chép cả kho thay vì đọc lại sổ | [`FullCopy`](../ma-nguon/cluster/raft.md#fullcopyjava) | [Trang 8, mục 11](08-phan-tan.md#11-máy-tụt-lại-quá-xa) |
| Chỉ một máy làm việc định kỳ | Ba máy cùng hẹn giờ mà chỉ máy chính chạy | [`LeaderOnlySchedules`](../ma-nguon/cluster/raft.md#leaderonlyschedulesjava) | [Trang 8, mục 9](08-phan-tan.md#9-nhận-vai-và-thôi-vai) |
| CAP | Mất liên lạc thì chọn đúng hay chọn luôn trả lời | [`Leadership`](../ma-nguon/cluster/raft.md#leadershipjava) | [kỹ hơn](#cap-và-chia-mảnh) |
| Chia mảnh (sharding) | Mỗi máy giữ một phần dữ liệu. Dự án **chưa có** |  | [kỹ hơn](#cap-và-chia-mảnh) |

## 10. Kỹ thuật dữ liệu

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| ETL | Lấy ra, biến đổi, nạp vào | [`Importer`](../ma-nguon/ingest/nap.md#importerjava) | [Trang 9, mục 1](09-du-lieu.md#1-năm-loại-nguồn-một-giao-diện) |
| CSV | Tưởng đơn giản, nhưng có nháy, xuống dòng, dấu phân cách | [`CsvReader`](../ma-nguon/ingest/dinh-dang.md#csvreaderjava) | [Trang 9, mục 2](09-du-lieu.md#2-csv-không-đơn-giản-như-vẻ-ngoài) |
| Excel, JSON | Những khuôn khác, cùng một giao diện đọc | [`ExcelFile`](../ma-nguon/ingest/dinh-dang.md#excelfilejava), [`JsonReader`](../ma-nguon/ingest/dinh-dang.md#jsonreaderjava) | [Trang 9, mục 1](09-du-lieu.md#1-năm-loại-nguồn-một-giao-diện) |
| Đọc theo dòng chảy | Mỗi lúc chỉ giữ một dòng, file lớn cũng không sao | [`RowReader`](../ma-nguon/ingest/dinh-dang.md#rowreaderjava) | [Trang 9, mục 2](09-du-lieu.md#2-csv-không-đơn-giản-như-vẻ-ngoài) |
| Nhận ra kiểu dữ liệu | Nhìn cột toàn số thì là số | [`ColumnProfile`](../ma-nguon/ingest/tu-bang.md#columnprofilejava) | [Trang 9, mục 3](09-du-lieu.md#3-đổi-kiểu-chữ-thành-số-ngày-đúngsai) |
| Bảng thành đồ thị | Khóa ngoại thành cạnh, bảng nối thành cạnh có thuộc tính | [`GraphPlanner`](../ma-nguon/ingest/tu-bang.md#graphplannerjava) | [Trang 9, mục 4](09-du-lieu.md#4-bảng-quan-hệ-thành-đồ-thị) |
| Đọc cấu trúc qua JDBC | Hỏi cơ sở dữ liệu có bảng nào, cột nào, khóa nào | [`DatabaseReader`](../ma-nguon/ingest/noi-nguon.md#databasereaderjava) | [Trang 9, mục 7](09-du-lieu.md#7-đọc-từ-cơ-sở-dữ-liệu-khác) |
| Chạy tiếp từ chỗ dở | Ghi chỗ đã đọc cùng lúc với dữ liệu | [`ImportRunner`](../ma-nguon/ingest/viec-nhap.md#importrunnerjava) | [Trang 9, mục 5](09-du-lieu.md#5-nhập-mà-không-sợ-mất-điện) |
| File dòng lỗi | Dòng hỏng để riêng, dòng tốt vẫn vào | [`ErrorFile`](../ma-nguon/ingest/nap.md#errorfilejava) | [kỹ hơn](#java-io-và-nio) |
| Nhập song song | Nhiều luồng mà không giẫm lên cùng một đỉnh | [`Splitter`](../ma-nguon/ingest/nap.md#splitterjava) | [Trang 9, mục 6](09-du-lieu.md#6-chia-một-đợt-cho-nhiều-luồng) |
| Kafka: topic, partition, offset | Cuốn sổ chung, chia tập, và số trang đang đọc | [`KafkaSource`](../ma-nguon/ingest/noi-nguon.md#kafkasourcejava) | [Trang 9, mục 8](09-du-lieu.md#8-kafka-trong-năm-phút) |
| Nhóm người đọc | Nhiều máy chia nhau các tập của cuốn sổ | [`KafkaSource`](../ma-nguon/ingest/noi-nguon.md#kafkasourcejava) | [Trang 9, mục 8](09-du-lieu.md#8-kafka-trong-năm-phút) |
| Ít nhất một lần, đúng một lần | Có thể nhận trùng, và cách để trùng cũng không sao | [`LiveImports`](../ma-nguon/ingest/viec-nhap.md#liveimportsjava) | [Trang 9, mục 8](09-du-lieu.md#8-kafka-trong-năm-phút) |
| Transactional Outbox | Ghi tin vào cùng giao dịch, gửi đi sau | [`OutboxService`](../ma-nguon/graphdata/bao-tri.md#outboxservicejava), [`ChangeRecorder`](../ma-nguon/graphdata/bao-tri.md#changerecorderjava) | [Trang 9, mục 9](09-du-lieu.md#9-báo-thay-đổi-ra-ngoài-transactional-outbox) |
| Việc chạy nền | Giao việc, nhận số phiếu, xem tiến độ | [`TaskService`](../ma-nguon/task/tac-vu.md#taskservicejava) | [Trang 9, mục 10](09-du-lieu.md#10-việc-chạy-nền-và-lịch) |
| Biểu thức cron | "2 giờ sáng mỗi ngày" viết thành năm, sáu ô | [`Cron`](../ma-nguon/shared/chung.md#cronjava) | [Trang 9, mục 10](09-du-lieu.md#10-việc-chạy-nền-và-lịch) |
| HDFS | Hệ thống file rải trên nhiều máy của Hadoop | [`HdfsSource`](../ma-nguon/ingest/noi-nguon.md#hdfssourcejava) | [Trang 9, mục 1](09-du-lieu.md#1-năm-loại-nguồn-một-giao-diện) |

## 11. Kỹ thuật AI

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| Mô hình ngôn ngữ (LLM) | Máy đoán chữ tiếp theo, giỏi tới mức như hiểu | [`AiGateway`](../ma-nguon/ai/cai-dat.md#aigatewayjava) | [Trang 10, mục 1](10-ai.md#1-mô-hình-ngôn-ngữ-là-gì-đủ-để-dùng) |
| Token | Mẩu chữ mà mô hình đọc và tính tiền | [`AiGateway`](../ma-nguon/ai/cai-dat.md#aigatewayjava) | [Trang 10, mục 1](10-ai.md#1-mô-hình-ngôn-ngữ-là-gì-đủ-để-dùng) |
| Prompt | Lời dặn, viết rõ như viết đặc tả | [`Prompt`](../ma-nguon/ai/cai-dat.md#promptjava) | [Trang 10, mục 3](10-ai.md#3-prompt-viết-lời-dặn-như-viết-đặc-tả) |
| Text-to-query | Câu tiếng Việt thành Cypher, rồi phải kiểm lại | [`QueryWriter`](../ma-nguon/ai/viet-cau.md#querywriterjava) | [Trang 10, mục 4](10-ai.md#4-từ-câu-hỏi-tới-cypher-tin-nhưng-phải-kiểm) |
| Tự sửa có giới hạn | Câu sai thì đưa lỗi cho mô hình sửa, vài lần thôi | [`QueryWriter`](../ma-nguon/ai/viet-cau.md#querywriterjava) | [Trang 10, mục 4](10-ai.md#4-từ-câu-hỏi-tới-cypher-tin-nhưng-phải-kiểm) |
| Đầu ra có cấu trúc | Bắt mô hình điền vào mẫu JSON | [`ExtractionResult`](../ma-nguon/ai/rut-trich.md#extractionresultjava) | [Trang 10, mục 5](10-ai.md#5-bắt-mô-hình-điền-vào-mẫu) |
| Embedding | Nghĩa thành dãy số, nghĩa gần thì số gần | [`DocumentIndex`](../ma-nguon/ai/tai-lieu.md#documentindexjava) | [Trang 10, mục 6](10-ai.md#6-embedding-biến-nghĩa-thành-con-số) |
| Độ giống cosine | Hai mũi tên lệch nhau bao nhiêu | [`DocumentIndex`](../ma-nguon/ai/tai-lieu.md#documentindexjava) | [Trang 10, mục 6](10-ai.md#6-embedding-biến-nghĩa-thành-con-số) |
| Chỉ mục đảo | Từ mỗi chữ tra ra những đoạn có chữ đó | [`DocumentIndex`](../ma-nguon/ai/tai-lieu.md#documentindexjava) | [Trang 10, mục 7](10-ai.md#7-tìm-theo-từ-kiểu-tiếng-việt) |
| BM25 | Chữ hiếm đáng giá hơn, đoạn ngắn đáng giá hơn | [`DocumentIndex`](../ma-nguon/ai/tai-lieu.md#documentindexjava) | [Trang 10, mục 7](10-ai.md#7-tìm-theo-từ-kiểu-tiếng-việt); [kỹ hơn](#bm25) |
| Tìm trộn (hybrid search) | Theo chữ và theo nghĩa cùng lúc | [`DocumentSearch`](../ma-nguon/ai/tai-lieu.md#documentsearchjava) | [Trang 10, mục 8](10-ai.md#8-trộn-hai-cách-tìm-hybrid-search-và-rrf) |
| Reciprocal Rank Fusion | Trộn hai bảng xếp hạng bằng thứ hạng, không bằng điểm | [`DocumentSearch`](../ma-nguon/ai/tai-lieu.md#documentsearchjava) | [Trang 10, mục 8](10-ai.md#8-trộn-hai-cách-tìm-hybrid-search-và-rrf) |
| Cắt đoạn (chunking) | Chia tài liệu thành mẩu vừa đủ một ý | [`TextSplitter`](../ma-nguon/ai/tai-lieu.md#textsplitterjava) | [Trang 10, mục 9](10-ai.md#9-rag-tra-sách-rồi-mới-trả-lời) |
| RAG | Tra sách rồi mới trả lời, kèm nguồn | [`AnswerService`](../ma-nguon/ai/tra-loi.md#answerservicejava) | [Trang 10, mục 9](10-ai.md#9-rag-tra-sách-rồi-mới-trả-lời) |
| GraphRAG | Nguồn gồm cả đỉnh, cạnh lân cận | [`GraphSearch`](../ma-nguon/ai/tra-loi.md#graphsearchjava) | [Trang 10, mục 9](10-ai.md#9-rag-tra-sách-rồi-mới-trả-lời) |
| Ảo giác | Mô hình nói sai rất tự tin | [`AnswerService`](../ma-nguon/ai/tra-loi.md#answerservicejava) | [Trang 10, mục 10](10-ai.md#10-bốn-hàng-rào) |
| Prompt injection | Lời dặn độc giấu trong tài liệu | [`AnswerService`](../ma-nguon/ai/tra-loi.md#answerservicejava) | [Trang 12, mục 9](12-web-va-bao-mat.md#9-năm-kiểu-tấn-công-nên-thuộc) |
| Người duyệt | Máy chỉ đề nghị, người mới quyết | [`ProposalService`](../ma-nguon/ai/rut-trich.md#proposalservicejava) | [Trang 10, mục 11](10-ai.md#11-ai-muốn-ghi-người-duyệt-đã) |
| MCP | Ổ cắm chung để trợ lý bên ngoài dùng công cụ của mình | [`GraphTools`](../ma-nguon/ai/mcp.md#graphtoolsjava) | [Trang 10, mục 12](10-ai.md#12-mcp-cho-trợ-lý-bên-ngoài-mượn-tay) |
| Tác tử (agent) | Mô hình chọn công cụ, chương trình chạy hộ, lặp lại | [`GraphTools`](../ma-nguon/ai/mcp.md#graphtoolsjava) | [Trang 10, mục 12](10-ai.md#12-mcp-cho-trợ-lý-bên-ngoài-mượn-tay) |
| Chấm điểm AI | Bộ câu hỏi có đáp án, chạy lại sau mỗi lần đổi | [Các bài kiểm thử](../ma-nguon/kiem-thu.md) | [Trang 10, mục 13](10-ai.md#13-kiểm-thử-thứ-mỗi-lần-trả-lời-một-khác) |

## 12. Web và bảo mật

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| HTTP | Một câu hỏi, một câu trả lời, không nhớ gì | [`GraphController`](../ma-nguon/catalog/dich-vu.md#graphcontrollerjava) | [Trang 12, mục 1](12-web-va-bao-mat.md#1-http-hỏi-một-câu-đáp-một-câu) |
| REST | Địa chỉ là danh từ, phương thức là động từ | [`GraphController`](../ma-nguon/catalog/dich-vu.md#graphcontrollerjava) | [Trang 12, mục 1](12-web-va-bao-mat.md#1-http-hỏi-một-câu-đáp-một-câu) |
| Mã trạng thái | 2xx được, 4xx bạn sai, 5xx tôi hỏng | [`ErrorStatus`](../ma-nguon/web/http.md#errorstatusjava) | [Trang 12, mục 1](12-web-va-bao-mat.md#1-http-hỏi-một-câu-đáp-một-câu) |
| Cookie | Tờ phiếu trình duyệt tự gửi kèm mỗi lần | [`LoginService`](../ma-nguon/auth/dich-vu.md#loginservicejava) | [Trang 12, mục 3](12-web-va-bao-mat.md#3-cookie-và-phiên-cho-http-một-trí-nhớ) |
| Phiên (session) | Trí nhớ của máy chủ về một lần đăng nhập | [`SessionService`](../ma-nguon/auth/dich-vu.md#sessionservicejava) | [Trang 12, mục 3](12-web-va-bao-mat.md#3-cookie-và-phiên-cho-http-một-trí-nhớ) |
| Băm mật khẩu, BCrypt | Đổi một chiều, cố tình chậm, để lộ cũng khó dò | [`PasswordVerifier`](../ma-nguon/auth/dich-vu.md#passwordverifierjava) | [Trang 12, mục 4](12-web-va-bao-mat.md#4-cất-mật-khẩu) |
| Muối (salt) | Hai người cùng mật khẩu vẫn ra hai chuỗi khác nhau | [`PasswordVerifier`](../ma-nguon/auth/dich-vu.md#passwordverifierjava) | [Trang 12, mục 4](12-web-va-bao-mat.md#4-cất-mật-khẩu) |
| Chống dò mật khẩu | Sai nhiều lần thì phải chờ | [`LoginGuard`](../ma-nguon/auth/dich-vu.md#loginguardjava) | [Trang 12, mục 4](12-web-va-bao-mat.md#4-cất-mật-khẩu) |
| API token | Chìa khóa cho chương trình, có hạn, thu hồi được | [`TokenService`](../ma-nguon/auth/dich-vu.md#tokenservicejava) | [Trang 12, mục 5](12-web-va-bao-mat.md#5-api-token-chìa-khóa-cho-chương-trình) |
| JWT | Tờ giấy có chữ ký, ai cũng đọc được nhưng không sửa được | [`SecurityConfig`](../ma-nguon/auth/api-va-bao-ve.md#securityconfigjava) | [Trang 12, mục 6](12-web-va-bao-mat.md#6-jwt-tờ-giấy-có-chữ-ký) |
| OAuth2 và OpenID Connect | Đăng nhập bằng tài khoản công ty mà không đưa mật khẩu | [`CompanyLogin`](../ma-nguon/auth/luat-va-bang.md#companyloginjava) | [Trang 12, mục 7](12-web-va-bao-mat.md#7-đăng-nhập-bằng-tài-khoản-công-ty) |
| PKCE | Chống kẻ khác nhặt được mã đăng nhập giữa đường | [`CompanyLogin`](../ma-nguon/auth/luat-va-bang.md#companyloginjava) | [Trang 12, mục 7](12-web-va-bao-mat.md#7-đăng-nhập-bằng-tài-khoản-công-ty) |
| RBAC | Quyền gắn với vai trò, vai trò gắn với người | [`Role`](../ma-nguon/auth/luat-va-bang.md#rolejava), [`SpaceRoles`](../ma-nguon/auth/dich-vu.md#spacerolesjava) | [Trang 12, mục 8](12-web-va-bao-mat.md#8-phân-quyền) |
| Quyền tới từng thuộc tính | Xem được người nhưng không thấy số giấy tờ | [`ElementVisibility`](../ma-nguon/graphdata/doc.md#elementvisibilityjava) | [Trang 12, mục 8](12-web-va-bao-mat.md#8-phân-quyền) |
| SQL injection | Dữ liệu chui vào thành câu lệnh | [`TableMetadataReader`](../ma-nguon/ingest/noi-nguon.md#tablemetadatareaderjava) | [Trang 12, mục 9](12-web-va-bao-mat.md#9-năm-kiểu-tấn-công-nên-thuộc) |
| XSS | Dữ liệu chui vào thành mã chạy trên trình duyệt người khác |  | [Trang 12, mục 9](12-web-va-bao-mat.md#9-năm-kiểu-tấn-công-nên-thuộc) |
| CSRF | Trang lạ mượn cookie của bạn để bấm hộ | [`SecurityConfig`](../ma-nguon/auth/api-va-bao-ve.md#securityconfigjava) | [Trang 12, mục 9](12-web-va-bao-mat.md#9-năm-kiểu-tấn-công-nên-thuộc) |
| SSRF | Nhờ máy chủ gọi vào mạng nội bộ hộ kẻ xấu | [`AllowedHosts`](../ma-nguon/ingest/noi-nguon.md#allowedhostsjava) | [Trang 12, mục 9](12-web-va-bao-mat.md#9-năm-kiểu-tấn-công-nên-thuộc) |
| CORS | Trang nào được đọc câu trả lời của máy chủ nào |  | [Trang 12, mục 10](12-web-va-bao-mat.md#10-vài-dòng-header-bảo-vệ) |
| Header bảo vệ | Vài dòng dặn trình duyệt đừng làm việc nguy hiểm | [`SecurityConfig`](../ma-nguon/auth/api-va-bao-ve.md#securityconfigjava) | [Trang 12, mục 10](12-web-va-bao-mat.md#10-vài-dòng-header-bảo-vệ) |
| OpenAPI, Swagger | Tài liệu API sinh từ mã | [`ApiDocs`](../ma-nguon/operations/dung-chung.md#apidocsjava) | [Trang 12, mục 11](12-web-va-bao-mat.md#11-openapi-tài-liệu-không-bao-giờ-cũ) |
| SSE | Máy chủ gửi dần từng mẩu qua một kết nối | [`EventStream`](../ma-nguon/web/http.md#eventstreamjava) | [Trang 12, mục 12](12-web-va-bao-mat.md#12-sse-trả-lời-dần-từng-chữ) |
| WebSocket | Hai bên nói lúc nào cũng được. Dự án **không dùng** |  | [Trang 12, mục 12](12-web-va-bao-mat.md#12-sse-trả-lời-dần-từng-chữ) |
| Nhật ký kiểm toán | Ai làm gì, lúc nào, từ đâu | [`AuditLog`](../ma-nguon/operations/nhat-ky.md#auditlogjava) | [Trang 2, mục 11](02-java-nang-cao.md#11-chú-thích-annotation-và-phản-xạ-reflection) |
| Quyền riêng tư | Lấy ít, giữ ngắn, cho xem đúng người | [`ShownProperties`](../ma-nguon/graphdata/doc.md#shownpropertiesjava) | [Trang 12, mục 13](12-web-va-bao-mat.md#13-quyền-riêng-tư-chuyện-của-dữ-liệu-về-người) |
| Mã hóa bí mật khi cất | Mật khẩu nguồn dữ liệu nằm trong SQL dưới dạng đã khóa | [`Secrets`](../ma-nguon/shared/chung.md#secretsjava) | [Trang 12, mục 4](12-web-va-bao-mat.md#4-cất-mật-khẩu) |

## 13. Kiểm thử, công cụ, vận hành

| Khái niệm | Nghĩa trong một câu | Ở đâu trong dự án | Học ở |
|---|---|---|---|
| Maven | Người thợ dựng theo bản vẽ `pom.xml` | [Thư viện](../ma-nguon/thu-vien.md) | [Trang 11, mục 1](11-kiem-thu-van-hanh.md#1-maven-người-thợ-dựng-nhà-theo-bản-vẽ) |
| Unit test | Thử một mảnh nhỏ, chạy trong tích tắc | [`BytesTest`](../ma-nguon/kiem-thu.md) | [Trang 11, mục 2](11-kiem-thu-van-hanh.md#2-một-bài-kiểm-thử-gồm-ba-phần) |
| Integration test | Thử cả đường đi, có web và kho thật | [`ApiTest`](../ma-nguon/kiem-thu.md) | [Trang 11, mục 3](11-kiem-thu-van-hanh.md#3-bài-nhỏ-bài-to) |
| Đồ giả (mock, fake) | Thay người ngoài bằng người đóng thế nghe lời | [`FakeModel`](../ma-nguon/kiem-thu.md) | [Trang 11, mục 3](11-kiem-thu-van-hanh.md#3-bài-nhỏ-bài-to) |
| Kiểm thử ngẫu nhiên | Máy nghĩ ra hàng nghìn trường hợp, so với cách làm chậm mà chắc | [`RandomPatternTest`](../ma-nguon/kiem-thu.md) | [Trang 11, mục 5](11-kiem-thu-van-hanh.md#5-để-máy-nghĩ-ra-trường-hợp-bạn-không-nghĩ-tới) |
| Kiểm thử kiến trúc | Luật chia module được máy canh | [`ModuleTest`](../ma-nguon/kiem-thu.md) | [Trang 11, mục 7](11-kiem-thu-van-hanh.md#7-kiểm-thử-cả-kiến-trúc) |
| Độ phủ | Dòng nào chưa bài nào chạy qua |  | [Trang 11, mục 8](11-kiem-thu-van-hanh.md#8-ba-người-gác-cổng-nữa) |
| Phân tích tĩnh | Đọc mã tìm lỗi mà không chạy |  | [Trang 11, mục 8](11-kiem-thu-van-hanh.md#8-ba-người-gác-cổng-nữa) |
| Git | Cỗ máy thời gian của mã nguồn |  | [Trang 14, mục 2](14-cong-cu.md#2-git-cỗ-máy-thời-gian) |
| Đọc vết lỗi | `Caused by` cuối cùng, rồi dòng đầu tiên của mình |  | [Trang 14, mục 4](14-cong-cu.md#4-đọc-vết-lỗi) |
| Gỡ lỗi từng bước | Dừng ở một dòng, xem mọi biến |  | [Trang 14, mục 5](14-cong-cu.md#5-gỡ-lỗi-từng-bước) |
| Nhật ký | Chương trình kể lại nó đang làm gì |  | [Trang 14, mục 7](14-cong-cu.md#7-nhật-ký) |
| Chụp luồng, ghi JFR | Khám một chương trình đang chạy |  | [Trang 14, mục 8](14-cong-cu.md#8-khám-một-chương-trình-java-đang-chạy) |
| Đo tốc độ, p99 | Người chậm nhất trong một trăm người chờ bao lâu | [`SpeedCheck`](../ma-nguon/kiem-thu.md) | [Trang 11, mục 9](11-kiem-thu-van-hanh.md#9-tối-ưu-đo-trước-sửa-sau) |
| Docker | Đóng cả môi trường vào một cái hộp |  | [Trang 11, mục 10](11-kiem-thu-van-hanh.md#10-đóng-gói-từ-mã-tới-thứ-chạy-được) |
| CI | Máy sạch tự dựng và thử mỗi lần có mã mới |  | [Trang 14, mục 9](14-cong-cu.md#9-chạy-được-trên-máy-tôi) |
| Health check | Còn sống không, nhận khách được chưa | [`ClusterHealth`](../ma-nguon/cluster/chuyen-tiep.md#clusterhealthjava) | [Trang 11, mục 11](11-kiem-thu-van-hanh.md#11-vận-hành-nhìn-thấy-bên-trong-khi-đang-chạy) |
| Metrics, Prometheus | Số liệu theo thời gian để vẽ và báo động | [`MetricsRecorder`](../ma-nguon/operations/theo-doi.md#metricsrecorderjava) | [Trang 11, mục 11](11-kiem-thu-van-hanh.md#11-vận-hành-nhìn-thấy-bên-trong-khi-đang-chạy) |
| SBOM | Danh sách mọi thư viện bên trong, để tra lỗ hổng | [Thư viện](../ma-nguon/thu-vien.md) | [Trang 11, mục 8](11-kiem-thu-van-hanh.md#8-ba-người-gác-cổng-nữa) |
| React | Giao diện là hàm của trạng thái | [Giao diện](../ma-nguon/giao-dien.md) |  |

## Nói kỹ hơn

### Java I/O và NIO

**I/O** cũ là *dòng chảy*: `InputStream`, `Reader`. Đọc từ đầu tới cuối, từng chút một, không quay lại. Hợp với việc đọc một file CSV dài.

**NIO** là *khối*: `FileChannel` với `ByteBuffer`. Nhảy tới byte bất kỳ, cắt ngắn file, và ép dữ liệu xuống đĩa thật bằng `force(true)`.

Dự án dùng mỗi thứ đúng chỗ. [`ErrorFile`](../ma-nguon/ingest/nap.md#errorfilejava) cần "bỏ mọi thứ từ byte thứ 4.096 trở đi rồi viết tiếp", nên dùng `truncate` và `position` của NIO. Nhờ vậy khi máy khởi động lại giữa một đợt nhập, dòng lỗi không bị ghi hai lần. [`LogPosition`](../ma-nguon/cluster/raft.md#logpositionjava) ghi vị trí trong nhật ký Raft, mất điện là hỏng, nên phải gọi `force(true)`: không có nó thì `write` mới chỉ đưa dữ liệu tới bộ nhớ đệm của hệ điều hành.

> **Hay nhầm.** `flush()` không có nghĩa là đã nằm trên đĩa. Nó chỉ đẩy dữ liệu ra khỏi chương trình của bạn.

### Text block

Chuỗi nhiều dòng giữa hai cụm ba dấu nháy kép `"""`. Khoảng trắng chung ở đầu các dòng được bỏ đi, nên viết thụt lề theo mã mà nội dung không bị thụt. Hợp với câu SQL và lời dặn cho AI, vì đọc được như ngoài đời.

### Happens-before

Hai luồng chạy trên hai nhân, mỗi nhân có bộ nhớ đệm riêng, và trình biên dịch được phép đổi thứ tự lệnh. Vậy khi nào luồng B **chắc chắn** thấy điều luồng A đã ghi? Java trả lời bằng một danh sách luật gọi là *happens-before*. Bốn luật hay dùng:

| A làm trước | B làm sau thì thấy |
|---|---|
| Nhả một khóa | Lấy chính khóa đó |
| Ghi một biến `volatile` | Đọc chính biến đó |
| `thread.start()` | Mọi thứ trong luồng mới |
| Luồng kết thúc | Người gọi `join()` xong, hoặc `future.get()` xong |

Không có luật nào nối hai việc thì **không được hứa gì**, kể cả khi chạy thử một nghìn lần đều đúng. [`AlgorithmRun`](../ma-nguon/algorithm/may-toan-do-thi.md#algorithmrunjava) có cờ `volatile boolean stopped`: người dùng bấm hủy ở luồng này, các thợ đang tính ở luồng khác thấy ngay và dừng. Bỏ chữ `volatile` đi, vòng lặp có thể chạy mãi mà không bao giờ thấy cờ đổi.

### ThreadLocal

Một ngăn kéo riêng cho mỗi luồng: cùng một biến, mỗi luồng thấy giá trị của mình. Spring Security dùng nó để nhớ *ai đang đăng nhập* suốt một yêu cầu. Hệ quả hay làm người mới mất một buổi: giao việc sang luồng khác thì luồng đó **không biết người dùng là ai**. Dự án có [`CurrentUser`](../ma-nguon/auth/hop-dong.md#currentuserjava) để mang danh tính sang.

Ở mã của dự án bạn còn gặp `ThreadLocalRandom`: máy sinh số ngẫu nhiên riêng cho mỗi luồng, khỏi tranh nhau một cái. [`GraphStore`](../ma-nguon/store/kho.md#graphstorejava) dùng nó để chờ một khoảng ngẫu nhiên trước khi thử lại, nhờ vậy hai người vừa va nhau không va lại đúng nhịp cũ.

### Filter và interceptor

Cùng là trạm gác trước controller, nhưng đứng ở hai chỗ:

| | Filter | Interceptor |
|---|---|---|
| Đứng ở | Ngoài cùng, trước cả Spring MVC | Bên trong, khi đã biết sẽ gọi hàm nào |
| Biết hàm Java nào sắp chạy | Không | Có, đọc được annotation của nó |
| Ví dụ | [`AccessFilter`](../ma-nguon/auth/api-va-bao-ve.md#accessfilterjava) chặn địa chỉ mạng lạ, [`ForwardFilter`](../ma-nguon/cluster/chuyen-tiep.md#forwardfilterjava) chuyển yêu cầu sang máy chính | [`AuditInterceptor`](../ma-nguon/operations/nhat-ky.md#auditinterceptorjava) đọc `@Audit` để ghi ai đã làm gì |

Quy tắc chọn: cần chặn thật sớm thì filter, cần biết hàm nào thì interceptor.

### DTO và kiểm dữ liệu vào

**DTO** (*data transfer object*) là lớp chỉ để chở dữ liệu qua ranh giới. [`VertexRequest`](../ma-nguon/graphdata/dich-vu.md#vertexrequestjava) có đúng ba ô: `id`, `label`, `properties`. Vì sao không nhận thẳng [`Vertex`](../ma-nguon/graphdata/kieu.md#vertexjava)? Vì khi đó người gửi điền được cả những ô mà họ không có quyền điền, và đổi tên một trường bên trong là hỏng mọi chương trình đang gọi API.

**Kiểm ở đâu?** Spring có sẵn `@NotBlank`, `@Valid`. Dự án **không dùng** chúng, mà gọi hàm `check(điều kiện, "câu tiếng Việt")` của [`DomainException`](../ma-nguon/shared/chung.md#domainexceptionjava) trong phần nghiệp vụ. Được: luật vẫn đúng khi gọi từ việc chạy nền hay từ bài kiểm thử, không chỉ từ web. Mất: nhìn vào DTO không thấy ngay luật. Đi làm bạn sẽ gặp cả hai kiểu.

### Giao dịch bằng mã và bẫy tự gọi

`@Transactional` hoạt động nhờ một **người đứng thay** bọc bên ngoài đối tượng. Hàm `a()` gọi `b()` của *chính mình* thì đi thẳng, không qua người đứng thay, nên `@Transactional` trên `b()` **im lặng không có tác dụng**. Không báo lỗi gì.

Ba cách tránh: để `b()` ở lớp khác; đặt annotation ở `a()`; hoặc dùng `TransactionTemplate` để nói thẳng đoạn nào nằm trong giao dịch.

[`BackupService`](../ma-nguon/operations/sao-luu.md#backupservicejava) chọn cách ba, vì một lần sao lưu có đoạn cần giao dịch và có đoạn thì không. *Chụp* phải nằm trong giao dịch, để cấu trúc và dữ liệu khớp nhau; nó ngắn, vì kho được chép bằng liên kết cứng. *Nén ra file* có thể mất hàng phút nên nằm ngoài, để không giữ kết nối SQL và không chặn người khác. *Ghi tên bản sao lưu vào danh sách* lại là một giao dịch ngắn nữa.

### Factory và Visitor

**Factory** là một chỗ duy nhất quyết định tạo lớp nào. [`Format`](../ma-nguon/ingest/dinh-dang.md#formatjava) nhận "csv", "json" hay "excel" rồi trả về người đọc phù hợp. Mã gọi nó không biết có bao nhiêu loại.

**Visitor** là cách cổ điển để làm nhiều việc khác nhau trên cùng một cây. Trong Java mới, sealed interface cộng với `switch` làm cùng việc đó mà ngắn hơn nhiều: [`Evaluator`](../ma-nguon/query/gia-tri.md#evaluatorjava) tính giá trị, [`SemanticChecker`](../ma-nguon/query/cu-phap.md#semanticcheckerjava) kiểm nghĩa, [`ExprText`](../ma-nguon/query/cu-phap.md#exprtextjava) viết lại thành chữ, cả ba cùng đi trên cây [`Expr`](../ma-nguon/query/cu-phap.md#exprjava). Thêm một loại nút mới thì những `switch` liệt kê đủ nhánh không biên dịch được nữa, nên không quên chỗ nào.

### DDD

*Domain-Driven Design*, thiết kế theo miền nghiệp vụ. Ý chính: mã nói cùng thứ tiếng với người dùng nghiệp vụ, và ranh giới của mã đi theo ranh giới của nghiệp vụ.

| Từ của DDD | Nghĩa | Trong dự án |
|---|---|---|
| Ubiquitous language | Một từ, một nghĩa, từ cuộc họp tới tên lớp | "Đề xuất" là [`Proposal`](../ma-nguon/ai/rut-trich.md#proposaljava), "bản sao lưu" là [`Backup`](../ma-nguon/operations/sao-luu.md#backupjava) |
| Bounded context | Vùng mà một từ giữ nguyên nghĩa | Mỗi module. `Label` ở `schema` là khai báo loại, ở nơi khác không ai được định nghĩa lại |
| Entity | Có danh tính, đổi thuộc tính vẫn là nó | [`Graph`](../ma-nguon/catalog/hop-dong.md#graphjava), [`Account`](../ma-nguon/auth/luat-va-bang.md#accountjava) |
| Value object | Không danh tính, bằng nhau khi mọi ô bằng nhau | [`EdgeId`](../ma-nguon/graphdata/kieu.md#edgeidjava), [`Condition`](../ma-nguon/graphdata/kieu.md#conditionjava) |
| Domain event | Điều đã xảy ra, ở thì quá khứ | [`GraphCreated`](../ma-nguon/catalog/hop-dong.md#graphcreatedjava), [`AccountDeleted`](../ma-nguon/auth/hop-dong.md#accountdeletedjava) |
| Repository | Nơi cất và lấy lại | [`GraphRepository`](../ma-nguon/catalog/luat-va-bang.md#graphrepositoryjava) |

Dự án **không** theo DDD trọn vẹn. Nhiều bảng SQL là record đơn giản, luật nằm ở service. Những chỗ luật thật sự rối thì mới có lớp miền riêng, không dính web hay SQL: [`SchemaDraft`](../ma-nguon/schema/luat.md#schemadraftjava) giữ luật đổi schema, [`ProposalMerger`](../ma-nguon/ai/rut-trich.md#proposalmergerjava) giữ luật gộp người trùng tên khi AI đọc tài liệu. Làm DDD ở mọi chỗ, kể cả chỗ chỉ lưu rồi đọc, là tốn công vô ích.

### CQRS

*Command Query Responsibility Segregation*: tách đường **ghi** khỏi đường **đọc**, vì hai bên cần hình dạng dữ liệu khác nhau. Dạng nhẹ là hai interface. Dạng nặng là hai kho riêng, kho đọc được cập nhật sau nhờ sự kiện, đổi lại người dùng có thể thấy dữ liệu cũ một lúc.

Dự án chỉ có **dạng nhẹ nhất**: [`GraphReadSession`](../ma-nguon/graphdata/hop-dong.md#graphreadsessionjava) cho ai chỉ đọc, [`GraphWriteSession`](../ma-nguon/graphdata/hop-dong.md#graphwritesessionjava) mở rộng nó cho ai cần ghi. Một câu truy vấn luôn bắt đầu với phiên chỉ đọc. Gặp lệnh ghi thì [`LimitedGraphSession`](../ma-nguon/execution/hop-dong.md#limitedgraphsessionjava) báo [`WriteNeeded`](../ma-nguon/execution/hop-dong.md#writeneededjava), và câu được chạy lại từ đầu trong một giao dịch ghi. Nhờ vậy câu chỉ đọc không bao giờ phải giữ khóa. Nói dự án "theo CQRS" là nói quá.

Chỗ giống ý tưởng nặng nhất là chỉ mục tìm tài liệu: SQL là bản gốc, [`DocumentIndex`](../ma-nguon/ai/tai-lieu.md#documentindexjava) là bản dựng riêng cho việc tìm, mất thì dựng lại được.

### Chuẩn hóa và B-tree

**Chuẩn hóa** là mỗi sự thật chỉ ghi một nơi. Bảng tài khoản có tên người, các bảng khác chỉ giữ tham chiếu tới đó. Ghi tên ở năm bảng thì đổi tên phải sửa năm chỗ, và sẽ có ngày quên một chỗ. Cái giá là khi đọc phải nối bảng.

**B-tree** là cây rất bẹt: mỗi nút chứa hàng trăm khóa đã xếp thứ tự. Một trăm triệu dòng chỉ cao ba, bốn tầng, nên tìm một dòng chỉ cần vài lần đọc đĩa. PostgreSQL dùng nó cho chỉ mục mặc định.

### LSM tree

Kho đồ thị dùng RocksDB, mà RocksDB dùng LSM thay vì B-tree:

| | B-tree | LSM |
|---|---|---|
| Ghi | Tìm đúng trang rồi sửa tại chỗ, nhảy khắp đĩa | Ghi vào bộ nhớ và nhật ký, đầy thì đổ cả mẻ xuống một file mới |
| Đọc một khóa | Đi một đường từ gốc xuống | Có thể phải hỏi nhiều file. Bloom filter giúp bỏ qua phần lớn |
| Việc nền | Ít | Phải trộn file cũ, gọi là *compaction* |
| Hợp với | Đọc nhiều, sửa lẻ | Ghi dồn dập |

Không có gì miễn phí. Ba thứ kéo nhau: ghi ít lần, đọc ít file, tốn ít chỗ. Được hai thì thiệt một. Cấu hình trong [`StoreEngine`](../ma-nguon/store/kho.md#storeenginejava) nén nhanh (LZ4) ở các tầng trên và nén chặt (ZSTD) ở tầng cuối, nơi chứa phần lớn dữ liệu.

### MVCC

*Multi-version concurrency control*, giữ nhiều phiên bản. Sửa không đè lên bản cũ mà thêm bản mới kèm số thứ tự. Người đọc bắt đầu ở số 100 thì chỉ nhìn những bản có số từ 100 trở xuống, mặc cho người khác ghi tiếp.

Lợi: **người đọc không chờ người ghi, người ghi không chờ người đọc**. Giá phải trả: bản cũ còn nằm đó tới khi không ai cần nữa. Vì vậy một ảnh chụp quên đóng sẽ làm đĩa phình ra, và [`SnapshotReader`](../ma-nguon/store/kho.md#snapshotreaderjava) luôn được mở trong `try-with-resources`. PostgreSQL cũng dùng MVCC, và lệnh `VACUUM` của nó chính là để dọn bản cũ.

### Mức cô lập

Hai giao dịch chạy cùng lúc được thấy việc của nhau tới đâu? SQL có bốn mức, càng xuống càng chặt và càng dễ phải chờ hoặc làm lại:

| Mức | Còn có thể gặp |
|---|---|
| Read uncommitted | Thấy cả thứ người khác chưa chốt |
| Read committed | Đọc hai lần ra hai kết quả, vì giữa chừng có người chốt |
| Repeatable read | Hai người cùng đọc rồi mỗi người ghi một nơi, ghép lại thành sai |
| Serializable | Không gì cả, như thể chạy lần lượt |

PostgreSQL và H2 mặc định là *read committed*, dự án để nguyên.

Phía RocksDB, giao dịch ghi cũng đọc bản mới nhất đã chốt. Chỗ nào **quyết định dựa vào thứ vừa đọc** thì phải giữ nó trước, bằng `getForUpdate` trong [`StoreTransaction`](../ma-nguon/store/kho.md#storetransactionjava). Ví dụ thêm cạnh An → Bình: giữ hai đỉnh, rồi mới kiểm chúng còn đó, rồi mới ghi. Không giữ thì giữa "kiểm" và "ghi" có người xóa mất Bình, để lại một cạnh lơ lửng.

Câu đọc dài thì khác: nó dùng ảnh chụp, nên thấy cả đồ thị ở **một** thời điểm từ đầu tới cuối.

### Phân trang bằng con trỏ

`OFFSET 1000000 LIMIT 20` bắt máy đọc một triệu dòng rồi vứt đi. Tệ hơn, có người thêm một dòng ở đầu thì trang sau lặp lại dòng cuối của trang trước.

**Con trỏ** thì nhớ khóa cuối cùng đã đọc, lần sau nhảy thẳng tới đó. Trang thứ một vạn nhanh như trang đầu. [`CursorPagination`](../ma-nguon/graphdata/doc.md#cursorpaginationjava) đổi khóa đó thành một chuỗi chữ rồi đưa cho người gọi cầm, máy chủ không phải nhớ gì. Nhược điểm: chỉ đi tới được, không nhảy ngay sang trang 57.

### CAP và chia mảnh

**CAP.** Khi mạng giữa hai nhóm máy bị đứt, hệ thống phải chọn một trong hai: *đúng* (nhóm thiểu số từ chối trả lời) hoặc *luôn trả lời* (có thể trả lời cũ). Không có cách thứ ba. Lúc mạng bình thường thì không phải chọn gì, nên câu "chọn hai trong ba" hay gây hiểu lầm.

Dự án chọn **đúng**: máy chính mất liên lạc với đa số thì thôi vai và ngừng nhận việc. Với quan hệ, tiền bạc, giấy tờ, trả lời sai tệ hơn là không trả lời. Mạng xã hội đếm lượt thích thì có thể chọn ngược lại.

**Chia mảnh** (*sharding*) là mỗi máy giữ một phần dữ liệu, để chứa được nhiều hơn một máy. Khác với sao chép, nơi mỗi máy giữ **toàn bộ**. Dự án chỉ có sao chép. Đồ thị rất khó chia mảnh: cắt kiểu gì cũng có nhiều cạnh nối hai máy, mà mỗi lần đi qua cạnh như vậy là một lần gọi mạng.

### DFS

*Depth-first search*: đi tới cùng một ngả rồi mới quay lại thử ngả khác. BFS dùng hàng đợi, DFS dùng ngăn xếp. BFS tìm được đường ngắn nhất, DFS thì không, nhưng DFS tốn ít bộ nhớ hơn trên đồ thị rộng và rất hợp với câu hỏi về *vòng* và *chỗ đứt*.

> **Hay nhầm.** Viết DFS bằng hàm tự gọi mình thì gọn, nhưng một chuỗi dài một triệu đỉnh sẽ làm tràn ngăn xếp. [`CutPoints`](../ma-nguon/algorithm/toan-do-thi.md#cutpointsjava) tự giữ đường quay về trong mảng `parent`, nên sâu bao nhiêu cũng chạy được.

### Khớp và cầu

**Khớp** (*articulation point*) là đỉnh mà bỏ đi thì mạng đứt thành nhiều mảnh. **Cầu** (*bridge*) là cạnh như vậy. Trong mạng giao dịch, khớp thường là người trung gian.

Cách ngây thơ: bỏ từng đỉnh rồi đếm mảnh, một triệu đỉnh là một triệu lần quét. Cách của Tarjan chỉ cần **một lượt DFS**. Đánh số các đỉnh theo thứ tự gặp. Với mỗi đỉnh, ghi thêm `low`: số nhỏ nhất mà phần nằm dưới nó vòng lên tới được. Phần dưới không vòng lên cao hơn đỉnh đang xét, nghĩa là chỉ dính với bên ngoài qua đỉnh đó, vậy nó là khớp. Mã nằm trọn trong một vòng lặp của [`CutPoints`](../ma-nguon/algorithm/toan-do-thi.md#cutpointsjava).

### Khớp hình con

Vẽ một hình nhỏ, tìm mọi chỗ trong đồ thị lớn có hình đó. Về lý thuyết đây là bài toán khó: không ai biết cách nào luôn nhanh. Trong thực tế thì được, vì loại đỉnh, chiều cạnh và điều kiện loại bỏ gần hết khả năng từ sớm.

[`SubgraphMatch`](../ma-nguon/algorithm/duong-di-va-cau-truc.md#subgraphmatchjava) không viết lại từ đầu mà dùng luôn phần khớp mẫu của bộ máy Cypher, chỉ thêm một luật: mỗi đỉnh trong hình phải là một đỉnh khác nhau.

### Bước đi ngẫu nhiên

Đứng ở An, chọn bừa một người quen, sang đó, lại chọn bừa. Ghi lại đường đi. Làm nhiều lần từ mọi đỉnh thì được những "câu văn" mà mỗi "chữ" là một đỉnh, đưa cho công cụ học máy đọc như đọc sách.

[`RandomWalks`](../ma-nguon/algorithm/duong-di-va-cau-truc.md#randomwalksjava) có hai núm chỉnh theo thuật toán *node2vec*: một núm nói có hay quay lại chỗ vừa rời không, một núm nói thích đi xa hay quanh quẩn gần. Cùng một đỉnh, cùng lượt thì lần nào chạy cũng ra đúng một đường, để kết quả kiểm lại được.

### FastRP

*Fast Random Projection*: đổi mỗi đỉnh thành một dãy số sao cho hai đỉnh có hàng xóm giống nhau thì dãy số gần nhau. Không cần huấn luyện, nên chạy nhanh.

1. Phát cho mỗi đỉnh một **dấu riêng**: dãy gần như toàn số 0, rải rác tám số 1 hoặc -1.
2. Mỗi đỉnh cộng dấu của các hàng xóm lại. An và Bình cùng quen Chi, Dung thì cộng ra gần giống nhau.
3. Lặp lại hai lần nữa trên kết quả vừa có, để thấy cả hàng xóm của hàng xóm.
4. Trộn ba bước lại, bước xa nhất chỉ tính nửa điểm.

Một chi tiết làm nên chất lượng: thành phố Hà Nội nối với một triệu người thì chung Hà Nội chẳng nói lên gì, nên [`FastRp`](../ma-nguon/algorithm/giong-nhau.md#fastrpjava) chia cho căn bậc hai của số người nối tới.

### BM25

Cách chấm điểm "đoạn này hợp với câu hỏi tới đâu" dựa trên chữ, có từ những năm 1990 mà tới nay vẫn khó thắng. Ba ý:

- **Chữ hiếm đáng giá hơn.** "nghỉ thai sản" nói lên nhiều hơn "của".
- **Lặp lại thì thêm điểm, nhưng thêm ít dần.** Mười lần không đáng gấp mười một lần.
- **Đoạn ngắn đáng giá hơn.** Có chữ đó trong hai câu thì trúng ý hơn là trong hai trang.

[`DocumentIndex`](../ma-nguon/ai/tai-lieu.md#documentindexjava) để Lucene tính, vì BM25 là cách chấm mặc định của nó. Điểm yếu là không hiểu nghĩa: hỏi "nghỉ đẻ" thì không ra đoạn viết "thai sản". Vì vậy mới cần trộn với tìm theo nghĩa.

## Những thứ dự án không dùng

Biết cái gì **không** có ở đây cũng quan trọng, vì đi làm sẽ gặp:

| Công nghệ | Vì sao dự án không dùng | Nên học khi nào |
|---|---|---|
| JPA, Hibernate | Bảng ít và đơn giản, Spring Data JDBC dễ đoán hơn | Rất sớm. Phần lớn dự án Java ở công ty có nó |
| Spring Batch | Phần nhập liệu cần ghi vị trí cùng giao dịch với RocksDB | Khi làm việc theo mẻ với SQL |
| Spring Cloud, Kubernetes | Dự án là một chương trình, không phải một đàn dịch vụ | Khi hệ thống đã thật sự tách ra nhiều dịch vụ |
| WebFlux, Reactor | Luồng ảo cho cùng lợi ích mà mã vẫn viết thẳng một mạch | Khi gặp dự án đã dùng sẵn |
| GraphQL, gRPC | Giao diện cũ dùng REST và như vậy là đủ | GraphQL khi nhiều loại màn hình cần dữ liệu khác nhau, gRPC khi dịch vụ gọi dịch vụ |
| MongoDB, Elasticsearch | RocksDB lo đồ thị, Lucene nhúng sẵn lo tìm kiếm | Khi một máy tìm kiếm không đủ |
| Spark, Flink | Chưa có dữ liệu lớn hơn một máy | Khi thật sự có |
| Học sâu, tự huấn luyện mô hình | Dùng mô hình có sẵn qua Spring AI | Khi mô hình có sẵn không đủ tốt, và có dữ liệu để dạy |

Tiếp theo: [Trang 1. Java căn bản](01-java-co-ban.md), hoặc quay lại [Mở đầu](00-mo-dau.md).
