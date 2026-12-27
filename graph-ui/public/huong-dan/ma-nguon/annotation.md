# Từ điển annotation

Annotation là những chữ bắt đầu bằng `@`. Bản thân nó **không làm gì cả**. Nó là một nhãn dán lên lớp, hàm hay tham số, để một chương trình khác đọc rồi làm theo: trình biên dịch Java, Spring, JUnit.

Ví dụ: `@Transactional` không tự mở giao dịch. Lúc khởi động, Spring thấy nhãn này thì đặt một lớp vỏ quanh đối tượng. Ai gọi hàm sẽ gọi vào lớp vỏ: vỏ mở giao dịch, gọi hàm thật, rồi chốt hoặc hủy. Hệ quả hay làm người mới vấp: **gọi hàm đó từ chính bên trong lớp thì không đi qua lớp vỏ**, nên nhãn không có tác dụng.

Trang này liệt kê đủ mọi annotation có trong mã máy chủ và mã kiểm thử. Mỗi mục trả lời ba câu: nó là gì, bỏ đi thì sao, và đang dùng ở đâu.

## Java

### `Override`

*Của Java. Dùng 497 chỗ trong mã chính, 12 chỗ trong mã kiểm thử.*

Nói với trình biên dịch: hàm này thực hiện hoặc thay một hàm đã khai ở lớp cha hoặc interface.

**Bỏ đi thì sao:** Vẫn chạy. Nhưng nếu gõ sai tên hay sai tham số, trình biên dịch sẽ coi đó là một hàm mới và không báo gì. Có nhãn thì báo lỗi ngay.

Ví dụ ở [`DocumentTask.type`](ai/tai-lieu.md#documenttasktype):

```java
@Override
```

### `FunctionalInterface`

*Của Java. Dùng 18 chỗ trong mã chính.*

Interface chỉ có đúng một hàm phải viết, nên truyền được một lambda `x -> …` vào chỗ cần nó.

**Bỏ đi thì sao:** Lambda vẫn dùng được. Nhưng ai lỡ thêm hàm thứ hai thì mọi chỗ dùng lambda gãy, thay vì báo lỗi ngay tại đây.

Ví dụ ở [`FastRp`](algorithm/giong-nhau.md#fastrpjava):

```java
@FunctionalInterface
```

### `SuppressWarnings`

*Của Java. Dùng 15 chỗ trong mã chính, 2 chỗ trong mã kiểm thử.*

Bảo trình biên dịch thôi cảnh báo một loại việc tại đúng chỗ này. Dự án coi mọi cảnh báo là lỗi, nên chỗ nào biết chắc là đúng thì phải nói rõ bằng nhãn này.

**Bỏ đi thì sao:** Không biên dịch được, vì dự án bật `-Werror`.

Ví dụ ở [`StartVertices.resolve`](algorithm/dich-vu.md#startverticesresolve-2):

```java
@SuppressWarnings("unchecked")
```

### `Target`

*Của Java. Dùng 12 chỗ trong mã chính, 2 chỗ trong mã kiểm thử.*

Khi tự viết một annotation: nói annotation đó được gắn ở đâu (hàm, lớp, tham số…).

**Bỏ đi thì sao:** Gắn nhầm chỗ nào cũng được, và không ai báo.

Ví dụ ở [`Allow`](auth/hop-dong.md#allowjava):

```java
@Target(ElementType.METHOD)
```

### `Retention`

*Của Java. Dùng 12 chỗ trong mã chính, 2 chỗ trong mã kiểm thử.*

Khi tự viết một annotation: nói nó sống tới lúc nào. `RUNTIME` là lúc chương trình đang chạy vẫn đọc ra được.

**Bỏ đi thì sao:** Mặc định nhãn biến mất trước lúc chạy, Spring không thấy, coi như không gắn.

Ví dụ ở [`Allow`](auth/hop-dong.md#allowjava):

```java
@Retention(RetentionPolicy.RUNTIME)
```

## Spring

### `Component`

*Của Spring. Dùng 102 chỗ trong mã chính, 6 chỗ trong mã kiểm thử.*

Bảo Spring tự tạo một đối tượng của lớp này khi khởi động, giữ lại một bản duy nhất và đưa vào nơi nào cần. Đối tượng đó gọi là *bean*.

**Bỏ đi thì sao:** Spring không biết tới lớp này. Nơi nào xin nó qua constructor sẽ làm ứng dụng không khởi động được.

Ví dụ ở [`GraphSearch`](ai/tra-loi.md#graphsearchjava):

```java
@Component
```

### `Service`

*Của Spring. Dùng 48 chỗ trong mã chính.*

Giống hệt `@Component` về tác dụng. Tên khác để người đọc biết ngay: lớp này chứa phần xử lý nghiệp vụ.

**Bỏ đi thì sao:** Như bỏ `@Component`: không có bean, ứng dụng không khởi động.

Ví dụ ở [`AnswerService`](ai/tra-loi.md#answerservicejava):

```java
@Service
```

### `Configuration`

*Của Spring. Dùng 11 chỗ trong mã chính.*

Lớp này chứa các hàm `@Bean`, tức là các công thức tạo đối tượng.

**Bỏ đi thì sao:** Các hàm `@Bean` bên trong không được gọi.

Ví dụ ở [`ModelFactory`](ai/cai-dat.md#modelfactoryjava):

```java
@Configuration
```

### `Bean`

*Của Spring. Dùng 23 chỗ trong mã chính, 5 chỗ trong mã kiểm thử.*

Spring gọi hàm này một lần khi khởi động và giữ kết quả làm bean. Dùng khi lớp cần tạo là của thư viện, không tự gắn `@Component` lên được.

**Bỏ đi thì sao:** Không ai gọi hàm này, đối tượng không được tạo.

Ví dụ ở [`ModelFactory.chatTokens`](ai/cai-dat.md#modelfactorychattokens):

```java
@Bean
```

### `Autowired`

*Của Spring. Dùng 1 chỗ trong mã chính, 220 chỗ trong mã kiểm thử.*

Chỉ cho Spring biết phải dùng constructor nào, khi một lớp có nhiều constructor. Lớp chỉ có một constructor thì không cần nhãn này, nên dự án hầu như không dùng nó.

**Bỏ đi thì sao:** Spring không biết chọn constructor nào và dừng khởi động.

Ví dụ ở [`MemoryGuard`](operations/theo-doi.md#memoryguard-tạo):

```java
@Autowired
```

### `Qualifier`

*Của Spring. Dùng 1 chỗ trong mã chính, 1 chỗ trong mã kiểm thử.*

Có nhiều bean cùng kiểu thì chọn theo tên.

**Bỏ đi thì sao:** Spring thấy nhiều ứng viên và dừng khởi động.

Ví dụ ở [`AuditController`](operations/nhat-ky.md#auditcontrollerjava):

```java
AuditController(AuditLog log, @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping addresses) {
```

### `SpringBootApplication`

*Của Spring Boot. Dùng 1 chỗ trong mã chính.*

Gộp ba việc: lớp cấu hình, tự cấu hình theo thư viện có mặt, và quét bean từ package này trở xuống.

**Bỏ đi thì sao:** Ứng dụng không dựng được máy chủ web, SQL, bảo mật…

Ví dụ ở `GraphPlatformApplication`:

```java
@SpringBootApplication
```

## Cài đặt

### `Value`

*Của Spring. Dùng 24 chỗ trong mã chính.*

Lấy một cài đặt trong `application.properties` (hoặc biến môi trường) đưa vào tham số. Cú pháp `${tên:giá trị khi không đặt}`.

**Bỏ đi thì sao:** Spring không biết lấy tham số này ở đâu và dừng khởi động.

Ví dụ ở [`DocumentIndex`](ai/tai-lieu.md#documentindex-tạo):

```java
@Value("${graph.ai.search-directory:./data/search}") Path root)
```

### `ConfigurationProperties`

*Của Spring Boot. Dùng 4 chỗ trong mã chính.*

Gom cả một nhóm cài đặt cùng phần đầu tên vào một record. Spring Boot tự đổi kiểu, ví dụ `30s` thành `Duration`.

**Bỏ đi thì sao:** Record không được điền gì từ cài đặt.

Ví dụ ở [`OidcSettings`](auth/dich-vu.md#oidcsettingsjava):

```java
@ConfigurationProperties("graph.oidc")
```

### `EnableConfigurationProperties`

*Của Spring Boot. Dùng 3 chỗ trong mã chính.*

Đưa record cài đặt được nêu tên vào Spring làm bean.

**Bỏ đi thì sao:** Nơi nào xin record cài đặt đó sẽ không có.

Ví dụ ở [`RaftNode`](cluster/raft.md#raftnodejava):

```java
@EnableConfigurationProperties(ClusterSettings.class)
```

### `ConfigurationPropertiesScan`

*Của Spring Boot. Dùng 1 chỗ trong mã chính.*

Tự tìm và đăng ký mọi record có `@ConfigurationProperties` trong dự án.

**Bỏ đi thì sao:** Phải nêu tên từng record một.

Ví dụ ở `GraphPlatformApplication`:

```java
@ConfigurationPropertiesScan
```

### `DefaultValue`

*Của Spring Boot. Dùng 18 chỗ trong mã chính.*

Giá trị dùng khi cài đặt này không được đặt.

**Bỏ đi thì sao:** Trường sẽ là null hoặc 0 khi không đặt.

Ví dụ ở [`OidcSettings`](auth/dich-vu.md#oidcsettings-tạo):

```java
@DefaultValue("false") boolean enabled,
```

### `ConditionalOnBooleanProperty`

*Của Spring Boot. Dùng 10 chỗ trong mã chính.*

Chỉ tạo bean khi một cài đặt bật/tắt có đúng giá trị. Nhờ vậy một bản đóng gói chạy được cả một máy lẫn nhiều máy.

**Bỏ đi thì sao:** Bean luôn được tạo, kể cả khi tính năng đang tắt.

Ví dụ ở [`CompanyLogin`](auth/luat-va-bang.md#companyloginjava):

```java
@ConditionalOnBooleanProperty("graph.oidc.enabled")
```

## Lịch và sự kiện

### `EnableScheduling`

*Của Spring. Dùng 1 chỗ trong mã chính.*

Cho phép các hàm `@Scheduled` chạy.

**Bỏ đi thì sao:** Mọi việc chạy định kỳ đứng im, không có lỗi nào.

Ví dụ ở `GraphPlatformApplication`:

```java
@EnableScheduling
```

### `Scheduled`

*Của Spring. Dùng 8 chỗ trong mã chính.*

Spring tự gọi hàm này theo chu kỳ. `fixedDelay` tính từ lúc lần trước **xong**, `fixedRate` tính từ lúc lần trước **bắt đầu**.

**Bỏ đi thì sao:** Hàm không bao giờ tự chạy.

Ví dụ ở [`StoreCleaner.clean`](catalog/dich-vu.md#storecleanerclean):

```java
@Scheduled(fixedDelayString = "${graph.store.clean-every:30s}")
```

### `EventListener`

*Của Spring. Dùng 44 chỗ trong mã chính, 1 chỗ trong mã kiểm thử.*

Hàm này được gọi khi có ai phát sự kiện đúng kiểu của tham số. Nó chạy **ngay trong lúc phát**, cùng luồng và cùng giao dịch SQL: hàm này lỗi thì việc gốc cũng bị hủy.

**Bỏ đi thì sao:** Sự kiện vẫn phát ra nhưng chỗ này không biết.

Ví dụ ở [`DocumentService.onGraphDeleted`](ai/tai-lieu.md#documentserviceongraphdeleted):

```java
@EventListener
```

### `TransactionalEventListener`

*Của Spring. Dùng 6 chỗ trong mã chính.*

Như `@EventListener`, nhưng đợi giao dịch SQL chốt xong mới chạy. Dùng cho việc không được làm nếu giao dịch bị hủy.

**Bỏ đi thì sao:** Việc có thể chạy cho một thay đổi rốt cuộc không xảy ra.

Ví dụ ở [`DocumentService.afterGraphDeleted`](ai/tai-lieu.md#documentserviceaftergraphdeleted):

```java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
```

### `Order`

*Của Spring. Dùng 3 chỗ trong mã chính.*

Thứ tự khi nhiều hàm cùng nghe một sự kiện, hoặc nhiều bộ lọc cùng xếp hàng. Số nhỏ đi trước.

**Bỏ đi thì sao:** Thứ tự không được bảo đảm.

Ví dụ ở [`GraphService.onLeadershipTaken`](catalog/dich-vu.md#graphserviceonleadershiptaken):

```java
@Order(Ordered.HIGHEST_PRECEDENCE)
```

### `PostConstruct`

*Của Jakarta. Dùng 2 chỗ trong mã chính.*

Chạy một lần, ngay sau khi Spring tạo xong đối tượng.

**Bỏ đi thì sao:** Phần chuẩn bị này không chạy.

Ví dụ ở [`BackupFiles.createDirectory`](operations/sao-luu.md#backupfilescreatedirectory):

```java
@PostConstruct
```

### `PreDestroy`

*Của Jakarta. Dùng 3 chỗ trong mã chính.*

Chạy khi ứng dụng tắt đúng cách.

**Bỏ đi thì sao:** Không kịp ghi nốt hay đóng những thứ đang mở.

Ví dụ ở [`AuditLog.stop`](operations/nhat-ky.md#auditlogstop):

```java
@PreDestroy
```

## SQL

### `Transactional`

*Của Spring. Dùng 88 chỗ trong mã chính.*

Mở một giao dịch SQL trước khi vào hàm, chốt khi hàm xong, hủy hết khi hàm ném lỗi. Có sẵn giao dịch rồi thì dùng chung.

**Bỏ đi thì sao:** Mỗi câu SQL tự chốt riêng. Lỗi ở giữa thì phần trước đã nằm lại trong bảng.

Ví dụ ở [`DocumentService.add`](ai/tai-lieu.md#documentserviceadd):

```java
@Transactional
```

### `Table`

*Của Spring Data. Dùng 29 chỗ trong mã chính.*

Record này là một dòng của một bảng SQL. Không ghi tên thì tên bảng suy từ tên record: `GraphVariable` thành `graph_variable`.

**Bỏ đi thì sao:** Vẫn chạy với repository, nhưng người đọc không biết đây là một bảng.

Ví dụ ở [`Chunk`](ai/tai-lieu.md#chunkjava):

```java
@Table("document_chunk")
```

### `Id`

*Của Spring Data. Dùng 28 chỗ trong mã chính.*

Cột khóa chính. Khi `save`, giá trị null nghĩa là dòng mới (`insert`), có giá trị là dòng cũ (`update`).

**Bỏ đi thì sao:** Spring Data không biết thêm hay sửa và báo lỗi.

Ví dụ ở [`Chunk`](ai/tai-lieu.md#chunkjava):

```java
public record Chunk(@Id Long id, long documentId, int seq, String content, byte[] vector, String embeddedBy) {
```

### `MappedCollection`

*Của Spring Data. Dùng 2 chỗ trong mã chính.*

Tập hợp này nằm ở một bảng khác, nối về đây bằng một cột. Spring Data đọc và ghi luôn cả tập hợp cùng đối tượng chủ.

**Bỏ đi thì sao:** Spring Data tự đoán tên cột nối và đoán sai.

Ví dụ ở [`Member`](auth/luat-va-bang.md#memberjava):

```java
@MappedCollection(idColumn = "member_id") Set<MemberRole> roles) {
```

### `Query`

*Của Spring Data. Dùng 81 chỗ trong mã chính.*

Viết thẳng câu SQL cho hàm của repository, thay vì để Spring Data suy ra từ tên hàm. `:tên` được thay bằng tham số cùng tên, luôn qua tham số của JDBC nên không bị chèn mã.

**Bỏ đi thì sao:** Spring Data cố suy ra câu SQL từ tên hàm, thường là không hiểu và dừng khởi động.

Ví dụ ở [`ChunkRepository.page`](ai/tai-lieu.md#chunkrepositoryjava):

```java
@Query("select * from document_chunk where document_id = :documentId and seq > :after order by seq limit :size")
```

### `Modifying`

*Của Spring Data. Dùng 45 chỗ trong mã chính.*

Đi cùng `@Query`: câu này đổi dữ liệu (`update`, `delete`, `insert`), không trả về dòng nào. Hàm trả về `int` thì đó là số dòng đã đổi.

**Bỏ đi thì sao:** Spring Data chờ kết quả đọc và báo lỗi khi chạy.

Ví dụ ở [`ChunkRepository.embed`](ai/tai-lieu.md#chunkrepositoryjava):

```java
@Modifying
```

## Web

### `RestController`

*Của Spring MVC. Dùng 45 chỗ trong mã chính.*

Lớp nhận yêu cầu HTTP. Giá trị mà hàm trả về được đổi thành JSON rồi gửi lại.

**Bỏ đi thì sao:** Không địa chỉ nào trong lớp này hoạt động.

Ví dụ ở [`AnswerController`](ai/tra-loi.md#answercontrollerjava):

```java
@RestController
```

### `RequestMapping`

*Của Spring MVC. Dùng 41 chỗ trong mã chính.*

Địa chỉ gốc chung cho mọi hàm trong controller.

**Bỏ đi thì sao:** Mỗi hàm phải tự ghi đủ địa chỉ.

Ví dụ ở [`AnswerController`](ai/tra-loi.md#answercontrollerjava):

```java
@RequestMapping(ApiPaths.GRAPH + "/answers")
```

### `GetMapping`

*Của Spring MVC. Dùng 83 chỗ trong mã chính.*

Nối một địa chỉ HTTP kiểu GET với hàm này. GET chỉ đọc, gọi bao nhiêu lần cũng không đổi gì.

**Bỏ đi thì sao:** Hàm vẫn còn đó nhưng không ai gọi tới được từ bên ngoài.

Ví dụ ở [`AskController.config`](ai/viet-cau.md#askcontrollerconfig):

```java
@GetMapping("/config")
```

### `PostMapping`

*Của Spring MVC. Dùng 63 chỗ trong mã chính.*

Nối một địa chỉ HTTP kiểu POST với hàm này. POST tạo mới hoặc yêu cầu làm một việc.

**Bỏ đi thì sao:** Hàm vẫn còn đó nhưng không ai gọi tới được từ bên ngoài.

Ví dụ ở [`AnswerController.answer`](ai/tra-loi.md#answercontrolleranswer):

```java
@PostMapping
```

### `PutMapping`

*Của Spring MVC. Dùng 26 chỗ trong mã chính.*

Nối một địa chỉ HTTP kiểu PUT với hàm này. PUT đặt lại giá trị, gọi hai lần giống nhau thì kết quả như gọi một lần.

**Bỏ đi thì sao:** Hàm vẫn còn đó nhưng không ai gọi tới được từ bên ngoài.

Ví dụ ở [`ProposalController.edit`](ai/rut-trich.md#proposalcontrolleredit):

```java
@PutMapping("/{id}/items/{item}")
```

### `DeleteMapping`

*Của Spring MVC. Dùng 27 chỗ trong mã chính.*

Nối một địa chỉ HTTP kiểu DELETE với hàm này. DELETE xóa.

**Bỏ đi thì sao:** Hàm vẫn còn đó nhưng không ai gọi tới được từ bên ngoài.

Ví dụ ở [`DocumentController.delete`](ai/tai-lieu.md#documentcontrollerdelete):

```java
@DeleteMapping("/{id}")
```

### `PathVariable`

*Của Spring MVC. Dùng 339 chỗ trong mã chính.*

Lấy một phần của địa chỉ. Địa chỉ có `{graph}` thì tham số `graph` nhận đúng chữ ở chỗ đó.

**Bỏ đi thì sao:** Spring coi tham số là một giá trị sau dấu `?` và để null.

Ví dụ ở [`AnswerController.answer`](ai/tra-loi.md#answercontrolleranswer):

```java
Object answer(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
```

### `RequestParam`

*Của Spring MVC. Dùng 71 chỗ trong mã chính.*

Lấy một giá trị sau dấu `?` của địa chỉ, ví dụ `?query=an`.

**Bỏ đi thì sao:** Với kiểu đơn giản vẫn lấy được, nhưng không nói được là bắt buộc hay không.

Ví dụ ở [`DocumentController.page`](ai/tai-lieu.md#documentcontrollerpage):

```java
@RequestParam(required = false) String query,
```

### `RequestBody`

*Của Spring MVC. Dùng 72 chỗ trong mã chính.*

Đọc phần thân JSON của yêu cầu thành đối tượng Java. Tên trong JSON viết kiểu `max_graph_number`, trong Java là `maxGraphNumber`.

**Bỏ đi thì sao:** Các trường của đối tượng đều null.

Ví dụ ở [`AnswerController.answer`](ai/tra-loi.md#answercontrolleranswer):

```java
Object answer(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
```

### `RequestPart`

*Của Spring MVC. Dùng 1 chỗ trong mã chính.*

Lấy một phần của yêu cầu nhiều phần (`multipart`), thường là file tải lên.

**Bỏ đi thì sao:** Không nhận được file.

Ví dụ ở [`GraphFileController.add`](graphdata/dich-vu.md#graphfilecontrolleradd):

```java
Object add(@PathVariable String space, @PathVariable String graph, @RequestPart MultipartFile file)
```

### `RestControllerAdvice`

*Của Spring MVC. Dùng 2 chỗ trong mã chính.*

Bọc quanh mọi controller: đổi câu trả lời hoặc bắt lỗi ở một chỗ duy nhất.

**Bỏ đi thì sao:** Mỗi controller phải tự làm việc đó.

Ví dụ ở [`ApiErrors`](web/http.md#apierrorsjava):

```java
@RestControllerAdvice
```

### `ExceptionHandler`

*Của Spring MVC. Dùng 1 chỗ trong mã chính.*

Hàm này được gọi khi một controller ném lỗi đúng kiểu của tham số.

**Bỏ đi thì sao:** Lỗi đi ra ngoài theo mẫu mặc định của Spring.

Ví dụ ở [`ApiErrors.handle`](web/http.md#apierrorshandle):

```java
@ExceptionHandler
```

### `Valid`

*Của Jakarta. Dùng 1 chỗ trong mã chính.*

Kiểm các điều kiện khai trên trường (như `@NotBlank`) trước khi vào hàm.

**Bỏ đi thì sao:** Các điều kiện đó chỉ là chữ, không ai kiểm.

Ví dụ ở [`LoginController.login`](auth/api-va-bao-ve.md#logincontrollerlogin):

```java
Object login(@Valid @RequestBody Login login, HttpServletRequest request, HttpServletResponse response) {
```

### `NotBlank`

*Của Jakarta. Dùng 2 chỗ trong mã chính.*

Trường phải có chữ, không được để trống hay toàn dấu cách.

**Bỏ đi thì sao:** Nhận cả giá trị trống.

Ví dụ ở [`LoginController`](auth/api-va-bao-ve.md#logincontrollerjava):

```java
@NotBlank(message = "Chưa nhập tên đăng nhập") String userName,
```

### `DateTimeFormat`

*Của Spring. Dùng 2 chỗ trong mã chính.*

Cách đọc ngày từ chữ trong địa chỉ.

**Bỏ đi thì sao:** Đọc theo ngôn ngữ của máy, mỗi nơi một kiểu.

Ví dụ ở [`AuditController.page`](operations/nhat-ky.md#auditcontrollerpage):

```java
@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
```

## JSON

### `JsonProperty`

*Của Jackson. Dùng 10 chỗ trong mã chính.*

Tên của trường này trong JSON, khi nó khác tên trong Java.

**Bỏ đi thì sao:** Tên trong JSON suy từ tên Java, giao diện không nhận ra.

Ví dụ ở [`LabelFieldsResponse`](graphdata/dich-vu.md#labelfieldsresponsejava):

```java
@JsonProperty("nullableProps") List<String> nullable,
```

### `JsonIgnore`

*Của Jackson. Dùng 3 chỗ trong mã chính.*

Không đưa trường này vào JSON.

**Bỏ đi thì sao:** Thông tin nội bộ bị gửi ra ngoài.

Ví dụ ở [`SavedQuery`](query/lich-su.md#savedqueryjava):

```java
@JsonIgnore long graphId,
```

### `JsonPropertyOrder`

*Của Jackson. Dùng 3 chỗ trong mã chính.*

Thứ tự các trường khi ghi ra JSON.

**Bỏ đi thì sao:** Thứ tự có thể khác đi. Với máy thì không sao, với mô hình AI thì có: nó viết theo thứ tự này.

Ví dụ ở [`SuggestedSchema`](ai/rut-trich.md#suggestedschemajava):

```java
@JsonPropertyOrder({"vertices", "edges"})
```

### `JsonUnwrapped`

*Của Jackson. Dùng 2 chỗ trong mã chính.*

Trải các trường của đối tượng con ra ngang hàng với trường của đối tượng cha.

**Bỏ đi thì sao:** JSON có thêm một tầng lồng nhau.

Ví dụ ở [`SchemaViews`](schema/dich-vu.md#schemaviewsjava):

```java
record EdgeLabelView(@JsonUnwrapped EdgeLabel label, List<String> children) {}
```

### `JsonFormat`

*Của Jackson. Dùng 1 chỗ trong mã chính.*

Cách viết giá trị này trong JSON, thường dùng cho ngày giờ.

**Bỏ đi thì sao:** Viết theo mẫu chung của ứng dụng.

Ví dụ ở [`EmbeddingLayout`](algorithm/giong-nhau.md#embeddinglayoutjava):

```java
@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime computedAt,
```

## Quyền

### `PreAuthorize`

*Của Spring Security. Dùng 11 chỗ trong mã chính.*

Tính một biểu thức trước khi vào hàm. Sai thì ném lỗi, người gọi nhận 403. `@permissions` là bean tên `permissions`, `#space` là tham số tên `space` của hàm.

**Bỏ đi thì sao:** Ai cũng gọi được.

Ví dụ ở [`Allow`](auth/hop-dong.md#allowjava):

```java
@PreAuthorize("permitAll()")
```

### `EnableMethodSecurity`

*Của Spring Security. Dùng 1 chỗ trong mã chính.*

Bật việc kiểm `@PreAuthorize` trên từng hàm.

**Bỏ đi thì sao:** Mọi nhãn quyền trên hàm đều mất tác dụng mà không có lỗi nào.

Ví dụ ở [`SecurityConfig`](auth/api-va-bao-ve.md#securityconfigjava):

```java
@EnableMethodSecurity(proxyTargetClass = true)
```

### `Audit`

*Của dự án, `web/api/Audit.java`. Dùng 116 chỗ trong mã chính.*

Mỗi lần địa chỉ này được gọi, ghi một dòng vào nhật ký với tên việc này. Mọi địa chỉ không phải GET đều phải có, có kiểm thử canh.

**Bỏ đi thì sao:** Kiểm thử báo lỗi. Nếu không có kiểm thử thì sẽ không biết ai đã làm việc này.

Ví dụ ở [`AnswerController.answer`](ai/tra-loi.md#answercontrolleranswer):

```java
@Audit("Hỏi đáp bằng AI")
```

### `Allow.Anyone`

*Của dự án, `auth/api/Allow.java`. Dùng 4 chỗ trong mã chính.*

Chỉ cho gọi khi người gọi là **bất kỳ ai, kể cả chưa đăng nhập**. Bên trong nó là một `@PreAuthorize` gọi `permitAll()`. Dùng cho trang đăng nhập.

**Bỏ đi thì sao:** Địa chỉ API không có nhãn quyền. Kiểm thử `AllowTest` sẽ báo lỗi, vì mỗi hàm controller phải mang đúng một nhãn.

Ví dụ ở [`LoginController.login`](auth/api-va-bao-ve.md#logincontrollerlogin):

```java
@Allow.Anyone
```

### `Allow.User`

*Của dự án, `auth/api/Allow.java`. Dùng 4 chỗ trong mã chính.*

Chỉ cho gọi khi người gọi là **người có tài khoản**. Bên trong nó là một `@PreAuthorize` gọi `isAuthenticated()`. Gọi bằng API token cũng được.

**Bỏ đi thì sao:** Địa chỉ API không có nhãn quyền. Kiểm thử `AllowTest` sẽ báo lỗi, vì mỗi hàm controller phải mang đúng một nhãn.

Ví dụ ở [`LoginController.context`](auth/api-va-bao-ve.md#logincontrollercontext):

```java
@Allow.User
```

### `Allow.SignedIn`

*Của dự án, `auth/api/Allow.java`. Dùng 9 chỗ trong mã chính.*

Chỉ cho gọi khi người gọi là **người đang đăng nhập bằng mật khẩu**. Bên trong nó là một `@PreAuthorize` gọi `permissions.signedIn()`. API token không dùng được, để ai lấy được token cũng không đổi được mật khẩu.

**Bỏ đi thì sao:** Địa chỉ API không có nhãn quyền. Kiểm thử `AllowTest` sẽ báo lỗi, vì mỗi hàm controller phải mang đúng một nhãn.

Ví dụ ở [`LinkController.link`](auth/api-va-bao-ve.md#linkcontrollerlink):

```java
@Allow.SignedIn
```

### `Allow.SuperAdmin`

*Của dự án, `auth/api/Allow.java`. Dùng 30 chỗ trong mã chính.*

Chỉ cho gọi khi người gọi là **quản trị hệ thống**. Bên trong nó là một `@PreAuthorize` gọi `permissions.superAdmin()`. Quyền cao nhất.

**Bỏ đi thì sao:** Địa chỉ API không có nhãn quyền. Kiểm thử `AllowTest` sẽ báo lỗi, vì mỗi hàm controller phải mang đúng một nhãn.

Ví dụ ở [`AiSettingController.get`](ai/cai-dat.md#aisettingcontrollerget):

```java
@Allow.SuperAdmin
```

### `Allow.SpaceAdmin`

*Của dự án, `auth/api/Allow.java`. Dùng 29 chỗ trong mã chính.*

Chỉ cho gọi khi người gọi là **quản trị của không gian đó**. Bên trong nó là một `@PreAuthorize` gọi `permissions.admin(#space)`. Hàm phải có tham số tên `space`.

**Bỏ đi thì sao:** Địa chỉ API không có nhãn quyền. Kiểm thử `AllowTest` sẽ báo lỗi, vì mỗi hàm controller phải mang đúng một nhãn.

Ví dụ ở [`MemberController.members`](auth/api-va-bao-ve.md#membercontrollermembers):

```java
@Allow.SpaceAdmin
```

### `Allow.SpaceMember`

*Của dự án, `auth/api/Allow.java`. Dùng 6 chỗ trong mã chính.*

Chỉ cho gọi khi người gọi là **thành viên của không gian đó**. Bên trong nó là một `@PreAuthorize` gọi `permissions.member(#space)`. Hàm phải có tham số tên `space`.

**Bỏ đi thì sao:** Địa chỉ API không có nhãn quyền. Kiểm thử `AllowTest` sẽ báo lỗi, vì mỗi hàm controller phải mang đúng một nhãn.

Ví dụ ở [`GraphController.page`](catalog/dich-vu.md#graphcontrollerpage):

```java
@Allow.SpaceMember
```

### `Allow.GraphReader`

*Của dự án, `auth/api/Allow.java`. Dùng 56 chỗ trong mã chính.*

Chỉ cho gọi khi người gọi là **người xem được ít nhất một phần của đồ thị**. Bên trong nó là một `@PreAuthorize` gọi `permissions.reads(#space, #graph)`. Ghi và xóa đỉnh cạnh cũng dùng nhãn này, vì quyền ghi còn tùy từng loại nên được kiểm lúc ghi.

**Bỏ đi thì sao:** Địa chỉ API không có nhãn quyền. Kiểm thử `AllowTest` sẽ báo lỗi, vì mỗi hàm controller phải mang đúng một nhãn.

Ví dụ ở [`AskController.config`](ai/viet-cau.md#askcontrollerconfig):

```java
@Allow.GraphReader
```

### `Allow.SpaceWriter`

*Của dự án, `auth/api/Allow.java`. Dùng 9 chỗ trong mã chính.*

Chỉ cho gọi khi người gọi là **người ghi được vào ít nhất một đồ thị của không gian**. Bên trong nó là một `@PreAuthorize` gọi `permissions.writesIn(#space)`. Dùng cho nguồn dữ liệu.

**Bỏ đi thì sao:** Địa chỉ API không có nhãn quyền. Kiểm thử `AllowTest` sẽ báo lỗi, vì mỗi hàm controller phải mang đúng một nhãn.

Ví dụ ở [`DatasourceController.page`](ingest/nguon-khai-bao.md#datasourcecontrollerpage):

```java
@Allow.SpaceWriter
```

### `Allow.GraphWriter`

*Của dự án, `auth/api/Allow.java`. Dùng 18 chỗ trong mã chính.*

Chỉ cho gọi khi người gọi là **người ghi được ít nhất một loại đỉnh hoặc cạnh**. Bên trong nó là một `@PreAuthorize` gọi `permissions.writes(#space, #graph)`. Dùng cho việc nhập dữ liệu.

**Bỏ đi thì sao:** Địa chỉ API không có nhãn quyền. Kiểm thử `AllowTest` sẽ báo lỗi, vì mỗi hàm controller phải mang đúng một nhãn.

Ví dụ ở [`DocumentController.add`](ai/tai-lieu.md#documentcontrolleradd):

```java
@Allow.GraphWriter
```

### `Allow.GraphRunner`

*Của dự án, `auth/api/Allow.java`. Dùng 11 chỗ trong mã chính.*

Chỉ cho gọi khi người gọi là **người được chạy truy vấn và thuật toán trên đồ thị**. Bên trong nó là một `@PreAuthorize` gọi `permissions.runs(#space, #graph)`. Xem được đồ thị chưa chắc chạy được truy vấn, vì truy vấn tốn máy.

**Bỏ đi thì sao:** Địa chỉ API không có nhãn quyền. Kiểm thử `AllowTest` sẽ báo lỗi, vì mỗi hàm controller phải mang đúng một nhãn.

Ví dụ ở [`AnswerController.answer`](ai/tra-loi.md#answercontrolleranswer):

```java
@Allow.GraphRunner
```

### `Allow.GraphKeeper`

*Của dự án, `auth/api/Allow.java`. Dùng 23 chỗ trong mã chính.*

Chỉ cho gọi khi người gọi là **người ghi và xóa được mọi loại của đồ thị**. Bên trong nó là một `@PreAuthorize` gọi `permissions.keeps(#space, #graph)`. Vì vậy họ đổi được cả schema.

**Bỏ đi thì sao:** Địa chỉ API không có nhãn quyền. Kiểm thử `AllowTest` sẽ báo lỗi, vì mỗi hàm controller phải mang đúng một nhãn.

Ví dụ ở [`ProposalController.suggest`](ai/rut-trich.md#proposalcontrollersuggest):

```java
@Allow.GraphKeeper
```

## Kiến trúc

### `ApplicationModule`

*Của Spring Modulith. Dùng 15 chỗ trong mã chính.*

Package này là một module. `allowedDependencies` là danh sách những module khác mà nó được gọi tới.

**Bỏ đi thì sao:** Gọi đi đâu cũng được, các module dần dính vào nhau. Có nhãn thì kiểm thử `ModuleTest` báo lỗi khi gọi ra ngoài danh sách.

Ví dụ ở [`ai`](ai/cai-dat.md#aipackage-infojava):

```java
@ApplicationModule(
```

### `NamedInterface`

*Của Spring Modulith. Dùng 29 chỗ trong mã chính.*

Mở package con này cho module khác dùng, dưới một cái tên. Package con không có nhãn này là phần kín.

**Bỏ đi thì sao:** Module khác chạm vào thì kiểm thử kiến trúc báo lỗi.

Ví dụ ở [`auth/api`](auth/hop-dong.md#authapipackage-infojava):

```java
@NamedInterface("api")
```

## AI

### `McpTool`

*Của Spring AI. Dùng 6 chỗ trong mã chính.*

Mở hàm này thành một công cụ cho trợ lý AI bên ngoài (giao thức MCP). `description` là lời cho AI đọc để biết khi nào nên dùng.

**Bỏ đi thì sao:** Trợ lý AI không thấy công cụ này.

Ví dụ ở [`GraphTools.listGraphs`](ai/mcp.md#graphtoolslistgraphs):

```java
@McpTool(
```

### `McpToolParam`

*Của Spring AI. Dùng 27 chỗ trong mã chính.*

Lời giải thích một tham số của công cụ, cho AI đọc.

**Bỏ đi thì sao:** AI phải đoán ý nghĩa từ tên tham số.

Ví dụ ở [`GraphTools`](ai/mcp.md#graphtoolsjava):

```java
@McpToolParam(description = "Loại đỉnh, lấy trong schema")
```

### `McpAnnotations`

*Của Spring AI. Dùng 0 chỗ trong mã chính.*

Nói trước tính chất của công cụ: chỉ đọc hay có ghi, có phá dữ liệu không, gọi lại có sao không.

**Bỏ đi thì sao:** Trợ lý AI phải hỏi người dùng trước mỗi lần gọi, hoặc gọi mà không biết là có ghi.

## Kiểm thử

### `SpringBootTest`

*Của Spring Boot. Dùng 0 chỗ trong mã chính, 2 chỗ trong mã kiểm thử.*

Khởi động cả ứng dụng Spring cho bài thử, với đủ bean như khi chạy thật.

**Bỏ đi thì sao:** Không có bean nào, `@Autowired` trong bài thử đều hỏng.

Ví dụ ở `AppTest`:

```java
@SpringBootTest
```

### `AutoConfigureMockMvc`

*Của Spring Boot. Dùng 0 chỗ trong mã chính, 1 chỗ trong mã kiểm thử.*

Cho sẵn `MockMvc`: gọi vào API đi qua đủ bộ lọc và kiểm quyền, nhưng không mở cổng mạng.

**Bỏ đi thì sao:** Phải mở cổng thật mới gọi được API.

Ví dụ ở `AppTest`:

```java
@AutoConfigureMockMvc
```

### `ActiveProfiles`

*Của Spring. Dùng 0 chỗ trong mã chính, 2 chỗ trong mã kiểm thử.*

Chọn bộ cài đặt. `test` nghĩa là đọc thêm `application-test.properties`.

**Bỏ đi thì sao:** Bài thử chạy trên dữ liệu thật của bạn trong thư mục `data`.

Ví dụ ở `AppTest`:

```java
@ActiveProfiles("test")
```

### `ExtendWith`

*Của JUnit. Dùng 0 chỗ trong mã chính, 3 chỗ trong mã kiểm thử.*

Gắn thêm một phần mở rộng vào vòng chạy của JUnit, ví dụ làm sạch dữ liệu giữa các bài.

**Bỏ đi thì sao:** Phần việc đó không chạy.

Ví dụ ở `AppTest`:

```java
@ExtendWith(SystemIdentity.class)
```

### `DynamicPropertySource`

*Của Spring. Dùng 0 chỗ trong mã chính, 2 chỗ trong mã kiểm thử.*

Đặt cài đặt bằng mã, cho những giá trị chỉ biết lúc chạy như số cổng.

**Bỏ đi thì sao:** Phải biết trước số cổng, hai bài chạy cùng lúc sẽ giành nhau.

Ví dụ ở `CompanyLoginTest.settings`:

```java
@DynamicPropertySource
```

### `TestPropertySource`

*Của Spring. Dùng 0 chỗ trong mã chính, 1 chỗ trong mã kiểm thử.*

Đổi vài cài đặt riêng cho lớp thử này.

**Bỏ đi thì sao:** Dùng cài đặt chung.

Ví dụ ở `UnreachableTest`:

```java
@TestPropertySource(
```

### `EnableJdbcRepositories`

*Của Spring Data. Dùng 0 chỗ trong mã chính, 1 chỗ trong mã kiểm thử.*

Bật việc tự viết phần thực hiện cho các interface Repository. Ứng dụng thật không cần vì Spring Boot tự bật.

**Bỏ đi thì sao:** Trong bài thử nhỏ không có Spring Boot thì không có Repository nào.

Ví dụ ở `RoleMigrationTest`:

```java
@EnableJdbcRepositories(basePackageClasses = RoleRepository.class)
```

### `EnabledIfEnvironmentVariable`

*Của JUnit. Dùng 0 chỗ trong mã chính, 2 chỗ trong mã kiểm thử.*

Chỉ chạy khi có biến môi trường đó, còn lại thì bỏ qua.

**Bỏ đi thì sao:** Máy không đủ điều kiện sẽ báo đỏ oan.

Ví dụ ở `DatabaseSourceTest`:

```java
@EnabledIfEnvironmentVariable(named = "GRAPH_TEST_POSTGRES", matches = ".+")
```

### `Import`

*Của Spring. Dùng 0 chỗ trong mã chính, 1 chỗ trong mã kiểm thử.*

Thêm vài lớp cấu hình vào ứng dụng của bài thử.

**Bỏ đi thì sao:** Các bean trong lớp đó không có.

Ví dụ ở `TaskTest`:

```java
@Import(TaskTest.Handlers.class)
```

### `TestConfiguration`

*Của Spring Boot. Dùng 0 chỗ trong mã chính, 1 chỗ trong mã kiểm thử.*

Cấu hình chỉ dùng cho kiểm thử, không lẫn vào ứng dụng thật.

**Bỏ đi thì sao:** Bean giả có thể lọt vào ứng dụng.

Ví dụ ở `TaskTest`:

```java
@TestConfiguration(proxyBeanMethods = false)
```

### `Test`

*Của JUnit. Dùng 0 chỗ trong mã chính, 514 chỗ trong mã kiểm thử.*

Hàm này là một bài kiểm thử. JUnit tự tìm và chạy.

**Bỏ đi thì sao:** Bài kiểm thử không bao giờ chạy mà cũng không ai biết.

Ví dụ ở `AnswerTest.answersFromEverywhere`:

```java
@Test
```

### `DisplayName`

*Của JUnit. Dùng 0 chỗ trong mã chính, 538 chỗ trong mã kiểm thử.*

Tên bài kiểm thử viết thành câu, hiện trong báo cáo.

**Bỏ đi thì sao:** Báo cáo chỉ có tên hàm.

Ví dụ ở `AnswerTest.answersFromEverywhere`:

```java
@DisplayName("Trả lời dựa trên câu truy vấn, phần đồ thị quanh các tên được nhắc và tài liệu; nguồn nào cũng có số")
```

### `AppTest`

*Của dự án. Dùng 0 chỗ trong mã chính, 47 chỗ trong mã kiểm thử.*

Dựng cả ứng dụng thật với SQL và RocksDB thật trong thư mục tạm, rồi gọi API như người dùng.

**Bỏ đi thì sao:** Không có ứng dụng để thử.

Ví dụ ở `AnswerTest`:

```java
@AppTest
```

### `PortTest`

*Của dự án. Dùng 0 chỗ trong mã chính, 4 chỗ trong mã kiểm thử.*

Như `@AppTest` nhưng mở cổng mạng thật, cho những bài cần kết nối thật.

**Bỏ đi thì sao:** Không có cổng để kết nối vào.

Ví dụ ở `StreamTest`:

```java
@PortTest
```

### `ParameterizedTest`

*Của JUnit. Dùng 0 chỗ trong mã chính, 38 chỗ trong mã kiểm thử.*

Chạy cùng một bài với nhiều bộ dữ liệu.

Ví dụ ở `AnswerTest.findsByName`:

```java
@ParameterizedTest
```

### `CsvSource`

*Của JUnit. Dùng 0 chỗ trong mã chính, 17 chỗ trong mã kiểm thử.*

Các bộ dữ liệu viết ngay tại chỗ, mỗi dòng một bộ.

Ví dụ ở `AnswerTest.findsByName`:

```java
@CsvSource(
```

### `ValueSource`

*Của JUnit. Dùng 0 chỗ trong mã chính, 13 chỗ trong mã kiểm thử.*

Danh sách giá trị, mỗi giá trị một lần chạy.

Ví dụ ở `AskTest.tellsTheModelWhichNamesAreReal`:

```java
@ValueSource(
```

### `MethodSource`

*Của JUnit. Dùng 0 chỗ trong mã chính, 5 chỗ trong mã kiểm thử.*

Lấy các bộ dữ liệu từ một hàm khác.

Ví dụ ở `CypherTest.reads`:

```java
@MethodSource("readings")
```

### `EnumSource`

*Của JUnit. Dùng 0 chỗ trong mã chính, 3 chỗ trong mã kiểm thử.*

Chạy với từng giá trị của một enum.

Ví dụ ở `AiGatewayTest.writes`:

```java
@EnumSource(Provider.class)
```

### `RepeatedTest`

*Của JUnit. Dùng 0 chỗ trong mã chính, 2 chỗ trong mã kiểm thử.*

Chạy lại nhiều lần, để bắt lỗi lúc có lúc không.

Ví dụ ở `ImporterTest.resumesExactly`:

```java
@RepeatedTest(5)
```

### `BeforeEach`

*Của JUnit. Dùng 0 chỗ trong mã chính, 28 chỗ trong mã kiểm thử.*

Chạy trước mỗi bài, để bài nào cũng bắt đầu sạch.

Ví dụ ở `AnswerTest.start`:

```java
@BeforeEach
```

### `AfterEach`

*Của JUnit. Dùng 0 chỗ trong mã chính, 17 chỗ trong mã kiểm thử.*

Chạy sau mỗi bài, để dọn.

Ví dụ ở `AnswerTest.stop`:

```java
@AfterEach
```

### `BeforeAll`

*Của JUnit. Dùng 0 chỗ trong mã chính, 6 chỗ trong mã kiểm thử.*

Chạy một lần trước cả lớp.

Ví dụ ở `GlobalAlgorithmsTest.fill`:

```java
@BeforeAll
```

### `AfterAll`

*Của JUnit. Dùng 0 chỗ trong mã chính, 4 chỗ trong mã kiểm thử.*

Chạy một lần sau cả lớp.

Ví dụ ở `CompanyLoginTest.stop`:

```java
@AfterAll
```

### `TempDir`

*Của JUnit. Dùng 0 chỗ trong mã chính, 8 chỗ trong mã kiểm thử.*

JUnit tạo một thư mục tạm, xong thì xóa.

Ví dụ ở `RaftNodeTest`:

```java
@TempDir
```

### `Timeout`

*Của JUnit. Dùng 0 chỗ trong mã chính, 2 chỗ trong mã kiểm thử.*

Quá giờ thì coi là hỏng.

Ví dụ ở `ForwarderTest`:

```java
@Timeout(30)
```

### `LocalServerPort`

*Của Spring Boot. Dùng 0 chỗ trong mã chính, 4 chỗ trong mã kiểm thử.*

Số cổng mà ứng dụng thử đang mở.

Ví dụ ở `StreamTest`:

```java
@LocalServerPort
```

### `TestInstance`

*Của JUnit. Dùng 0 chỗ trong mã chính, 7 chỗ trong mã kiểm thử.*

Dùng chung một đối tượng cho cả lớp, để các bài chia sẻ phần chuẩn bị tốn thời gian.

Ví dụ ở `GlobalAlgorithmsTest`:

```java
@TestInstance(Lifecycle.PER_CLASS)
```
