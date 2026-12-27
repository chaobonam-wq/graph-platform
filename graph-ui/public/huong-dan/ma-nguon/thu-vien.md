# Từ điển thư viện

Mọi kiểu mà mã máy chủ mượn từ bên ngoài, xếp theo thư viện. Khi đọc một file và gặp một tên lạ, tìm nó ở đây trước. Tên không có trong trang này thì là của dự án.

## Lỗi từ dịch vụ Claude

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `AnthropicException` | Mọi lỗi của thư viện Claude | 1 |
| `AnthropicIoException` | Không nối được tới dịch vụ | 1 |
| `AnthropicServiceException` | Dịch vụ trả lời bằng một mã lỗi | 1 |

## Yêu cầu gửi cho Claude

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `OutputConfig` | Lựa chọn về cách mô hình trả lời | 1 |

## Nhãn cho JSON

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `JsonFormat` | Cách viết ngày giờ trong JSON | 1 |
| `JsonIgnore` | Không đưa trường này vào JSON | 2 |
| `JsonProperty` | Đặt tên khác cho trường trong JSON | 4 |
| `JsonPropertyOrder` | Thứ tự các trường trong JSON | 1 |
| `JsonUnwrapped` | Trải trường của đối tượng con ra cùng tầng | 1 |

## Lỗi từ dịch vụ kiểu OpenAI

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `OpenAIException` | Mọi lỗi của thư viện OpenAI | 1 |
| `OpenAIIoException` | Không nối được tới dịch vụ | 1 |
| `OpenAIServiceException` | Dịch vụ trả lời bằng một mã lỗi | 1 |

## Đo máy ảo Java

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `CompositeData` | Gói số liệu kèm thông báo | 1 |
| `GarbageCollectionNotificationInfo` | Thông tin của một lần dọn bộ nhớ | 1 |
| `GarbageCollectorMXBean` | Xem bộ dọn bộ nhớ đã chạy bao nhiêu lần | 1 |
| `ManagementFactory` | Cửa vào mọi số đo của máy ảo Java | 4 |
| `MemoryPoolMXBean` | Xem từng vùng nhớ | 1 |
| `MemoryType` | Vùng nhớ đối tượng hay vùng khác | 1 |
| `Notification` | Thông báo từ máy ảo | 1 |
| `NotificationEmitter` | Nơi phát thông báo | 1 |
| `NotificationListener` | Người nghe thông báo | 1 |
| `OperatingSystemMXBean` | Đọc mức dùng CPU, bộ nhớ của máy | 2 |

## Bể kết nối SQL

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `HikariDataSource` | Giữ sẵn một số kết nối SQL để dùng chung | 1 |
| `HikariPoolMXBean` | Xem bể đang có bao nhiêu kết nối bận, rảnh | 1 |

## Đo đạc

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `MeterRegistry` | Nơi gom mọi số đo của ứng dụng | 2 |
| `ObservationRegistry` | Nơi nhận thông báo "việc này bắt đầu, kết thúc" | 1 |
| `Timer` | Đo thời gian và số lần của một việc | 1 |

## Giao thức MCP

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `CallToolResult` | Kết quả của một lần trợ lý AI gọi công cụ | 1 |
| `McpAnnotations` | Tính chất của công cụ | 1 |
| `McpServerCustomizer` | Chỉnh máy chủ MCP trước khi chạy | 1 |
| `McpTool` | Mở hàm thành công cụ cho trợ lý AI | 1 |
| `McpToolParam` | Giải thích một tham số | 1 |
| `StatelessSyncSpecification` | Bản khai máy chủ MCP không giữ phiên | 1 |

## Tài liệu API

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Components` | Các phần dùng chung trong tài liệu API | 1 |
| `GlobalOperationCustomizer` | Sửa mô tả của mọi địa chỉ API | 1 |
| `Info` | Tên và phiên bản của API | 1 |
| `IntegerSchema` | Mô tả một số nguyên | 1 |
| `ModelResolver` | Đổi kiểu Java thành mô tả trong tài liệu API | 1 |
| `OpenAPI` | Cả bản tài liệu API | 1 |
| `Operation` | Mô tả một địa chỉ API | 1 |
| `QueryParameter` | Mô tả một tham số sau dấu `?` | 1 |
| `SecurityRequirement` | Địa chỉ này cần đăng nhập kiểu nào | 1 |
| `SecurityScheme` | Mô tả một kiểu đăng nhập | 1 |
| `SpringDocUtils` | Dặn bộ sinh tài liệu bỏ qua hay thay kiểu nào | 1 |
| `Tag` | Nhóm các địa chỉ API | 1 |

## Vòng đời đối tượng

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `PostConstruct` | Chạy ngay sau khi tạo xong | 2 |
| `PreDestroy` | Chạy khi ứng dụng tắt | 3 |

## Tầng HTTP thấp nhất

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Cookie` | Mẩu dữ liệu trình duyệt giữ và gửi kèm mỗi yêu cầu | 1 |
| `DispatcherType` | Yêu cầu này là lần đầu, hay lần xử lý tiếp | 1 |
| `FilterChain` | Những bộ lọc còn lại phía sau | 4 |
| `HttpServletRequest` | Yêu cầu HTTP gửi tới | 19 |
| `HttpServletRequestWrapper` | Bọc yêu cầu lại để đổi vài thứ | 1 |
| `HttpServletResponse` | Câu trả lời HTTP gửi đi | 13 |
| `HttpSession` | Phiên đăng nhập | 4 |
| `ServletException` | Lỗi khi xử lý một yêu cầu | 4 |

## Kiểm dữ liệu vào

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `NotBlank` | Không được để trống | 1 |
| `Valid` | Kiểm các điều kiện khai trên trường | 1 |

## Đọc ghi dòng byte

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `BufferedInputStream` | Đọc từng cục lớn cho nhanh | 2 |
| `BufferedWriter` | Ghi chữ từng cục lớn cho nhanh | 2 |
| `ByteArrayInputStream` | Đọc từ một mảng byte như đọc file | 3 |
| `ByteArrayOutputStream` | Gom byte ghi ra vào bộ nhớ | 1 |
| `EOFException` | Đọc tới hết file mà vẫn còn cần | 1 |
| `FilterInputStream` | Bọc một dòng đọc để thêm việc | 1 |
| `InputStream` | Dòng byte để đọc | 14 |
| `InputStreamReader` | Đổi byte đọc được thành chữ | 1 |
| `InterruptedIOException` | Đang đọc ghi thì bị yêu cầu dừng | 1 |
| `IOException` | Lỗi đọc ghi | 42 |
| `OutputStream` | Dòng byte để ghi | 8 |
| `OutputStreamWriter` | Đổi chữ thành byte rồi ghi | 2 |
| `Reader` | Dòng chữ để đọc | 1 |
| `SequenceInputStream` | Nối nhiều dòng đọc thành một | 1 |
| `StringReader` | Đọc từ một chuỗi như đọc file | 1 |
| `UncheckedIOException` | Lỗi đọc ghi bọc lại để không phải khai `throws` | 14 |
| `Writer` | Dòng chữ để ghi | 2 |

## Tự viết annotation

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Annotation` | Kiểu chung của mọi annotation | 1 |
| `ElementType` | Chỗ được gắn: hàm, lớp, trường | 2 |
| `Retention` | Annotation sống tới lúc nào | 2 |
| `RetentionPolicy` | Các mức sống của annotation | 2 |
| `Target` | Annotation gắn được ở đâu | 3 |

## Số chính xác

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `BigDecimal` | Số thập phân chính xác tuyệt đối | 9 |
| `BigInteger` | Số nguyên lớn tùy ý | 2 |

## Mạng

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `ConnectException` | Không nối được tới máy kia | 1 |
| `InetAddress` | Địa chỉ IP | 1 |
| `InetSocketAddress` | Địa chỉ IP kèm số cổng | 1 |
| `Socket` | Một kết nối mạng | 1 |
| `URI` | Địa chỉ đã tách thành từng phần | 5 |
| `URISyntaxException` | Địa chỉ viết sai | 1 |
| `URLEncoder` | Đổi chữ có dấu, dấu cách thành dạng dùng được trong địa chỉ | 1 |

## Gọi HTTP ra ngoài

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `BodyHandlers` | Nhận phần thân thành chuỗi, file hay dòng đọc | 3 |
| `BodyPublisher` | Nguồn cho phần thân yêu cầu | 1 |
| `BodyPublishers` | Các kiểu nguồn có sẵn: chuỗi, file, dòng đọc | 1 |
| `HttpClient` | Người gọi HTTP có sẵn của Java | 3 |
| `HttpConnectTimeoutException` | Chờ nối quá lâu | 1 |
| `HttpRequest` | Yêu cầu sắp gửi | 3 |
| `HttpResponse` | Câu trả lời nhận về | 3 |
| `Version` | HTTP/1.1 hay HTTP/2 | 1 |

## Vùng byte

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `ByteBuffer` | Một mảng byte kèm vị trí đang đọc ghi | 12 |
| `CharBuffer` | Một mảng chữ kèm vị trí đang đọc ghi | 1 |

## Đọc ghi file

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `FileChannel` | Đọc ghi file ở mức thấp, ép được dữ liệu xuống đĩa | 2 |

## Bảng mã chữ

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `CharacterCodingException` | Byte không hợp với bảng mã | 2 |
| `Charset` | Một bảng mã, như UTF-8 | 3 |
| `CodingErrorAction` | Gặp byte lạ thì báo lỗi hay thay thế | 1 |
| `StandardCharsets` | Các bảng mã luôn có sẵn | 27 |

## File và thư mục

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Files` | Mọi việc với file: đọc, ghi, chép, xóa | 20 |
| `FileStore` | Ổ đĩa đang chứa file | 1 |
| `Path` | Đường dẫn tới một file | 29 |
| `PosixFilePermissions` | Quyền đọc ghi file trên Linux | 1 |
| `StandardCopyOption` | Lựa chọn khi chép: ghi đè, chuyển một phát | 3 |
| `StandardOpenOption` | Lựa chọn khi mở file | 3 |

## Bảo mật

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `MessageDigest` | Tính mã băm như SHA-256 | 2 |
| `NoSuchAlgorithmException` | Máy không có thuật toán này | 1 |
| `SecureRandom` | Số ngẫu nhiên không đoán được | 2 |

## Nói chuyện với SQL (JDBC)

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Array` | Một mảng nằm trong cột SQL | 1 |
| `Clob` | Đoạn chữ dài trong SQL | 1 |
| `Connection` | Một kết nối tới SQL | 5 |
| `DatabaseMetaData` | Hỏi SQL có những bảng, cột, khóa nào | 2 |
| `DataSource` | Nơi xin kết nối SQL | 2 |
| `Driver` | Phần nối tới một loại SQL | 1 |
| `DriverManager` | Danh sách các driver đang có | 1 |
| `PreparedStatement` | Câu SQL có chỗ trống điền tham số, không bị chèn mã | 2 |
| `ResultSet` | Các dòng SQL trả về | 4 |
| `ResultSetMetaData` | Tên và kiểu của các cột trả về | 1 |
| `SQLException` | Lỗi từ SQL | 5 |
| `Statement` | Câu SQL không có tham số | 1 |
| `Time` | Giờ trong ngày kiểu SQL | 1 |
| `Types` | Mã số các kiểu cột | 2 |

## Chữ theo ngôn ngữ

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Collator` | So sánh chữ đúng thứ tự tiếng Việt | 1 |
| `Normalizer` | Tách chữ và dấu, để bỏ dấu | 6 |
| `NumberFormat` | Viết số theo ngôn ngữ | 1 |

## Ngày giờ

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `ChronoField` | Từng phần của ngày: năm, tháng, giờ | 1 |
| `ChronoUnit` | Đơn vị: ngày, giờ, giây | 3 |
| `DateTimeException` | Ngày giờ không hợp lệ | 2 |
| `DateTimeFormatter` | Đọc và viết ngày giờ theo mẫu | 7 |
| `DateTimeFormatterBuilder` | Ghép một mẫu phức tạp từ nhiều phần | 1 |
| `DateTimeParseException` | Chữ không đúng mẫu ngày | 1 |
| `Duration` | Một khoảng thời gian | 27 |
| `Instant` | Một thời điểm, không tùy múi giờ | 6 |
| `LocalDate` | Ngày, không có giờ | 6 |
| `LocalDateTime` | Ngày và giờ, không có múi giờ | 92 |
| `LocalTime` | Giờ trong ngày | 1 |
| `OffsetDateTime` | Ngày giờ kèm độ lệch múi giờ | 5 |
| `ResolverStyle` | Chặt hay lỏng khi gặp ngày như 31/02 | 2 |
| `TemporalAccessor` | Bất cứ thứ gì hỏi được năm, tháng, ngày | 1 |
| `ZoneId` | Tên múi giờ | 6 |
| `ZoneOffset` | Độ lệch so với giờ gốc | 4 |

## Danh sách, bảng tra và tiện ích

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `AbstractMap` | Khung có sẵn để tự viết một `Map` | 2 |
| `ArrayDeque` | Hàng đợi thêm bớt nhanh ở hai đầu | 6 |
| `ArrayList` | Danh sách co giãn được | 126 |
| `Arrays` | Việc với mảng: sắp, so sánh, chép | 50 |
| `BitSet` | Dãy bit, nhớ "có/không" cho hàng triệu số mà rất ít bộ nhớ | 5 |
| `Collection` | Kiểu chung của danh sách và tập hợp | 49 |
| `Collections` | Tiện ích cho danh sách, gồm bản không sửa được | 22 |
| `Comparator` | Cách so sánh hai thứ để sắp thứ tự | 35 |
| `Deque` | Hàng đợi hai đầu | 6 |
| `DoubleSummaryStatistics` | Gom tổng, nhỏ nhất, lớn nhất, trung bình | 1 |
| `Entry` | Một cặp khóa và giá trị | 2 |
| `EnumMap` | Bảng tra có khóa là enum, rất gọn | 5 |
| `EnumSet` | Tập hợp giá trị enum, rất gọn | 3 |
| `HashMap` | Bảng tra nhanh, không giữ thứ tự | 49 |
| `HashSet` | Tập hợp không trùng, không giữ thứ tự | 43 |
| `HexFormat` | Đổi byte sang chữ số 16 và ngược lại | 1 |
| `IdentityHashMap` | Bảng tra coi hai đối tượng là một chỉ khi đúng cùng một đối tượng | 5 |
| `Iterator` | Lấy từng phần tử một, không cần có sẵn tất cả | 20 |
| `LinkedHashMap` | Bảng tra nhớ thứ tự thêm vào | 94 |
| `LinkedHashSet` | Tập hợp nhớ thứ tự thêm vào | 18 |
| `List` | Danh sách có thứ tự | 368 |
| `Locale` | Ngôn ngữ và vùng | 35 |
| `Map` | Bảng tra từ khóa ra giá trị | 271 |
| `NavigableMap` | Bảng tra có thứ tự, hỏi được khóa gần nhất | 1 |
| `NoSuchElementException` | Hỏi phần tử tiếp khi đã hết | 1 |
| `Objects` | So sánh, kiểm null an toàn | 28 |
| `Optional` | Có thể có, có thể không, thay cho trả về null | 65 |
| `PriorityQueue` | Hàng đợi luôn đưa ra phần tử nhỏ nhất trước | 3 |
| `Properties` | Các cặp tên và giá trị dạng chữ | 2 |
| `Random` | Số ngẫu nhiên thường | 1 |
| `Set` | Tập hợp không trùng | 97 |
| `SortedMap` | Bảng tra có thứ tự | 2 |
| `Spliterator` | Duyệt phần tử, chia đôi được để chạy song song | 1 |
| `Spliterators` | Tiện ích tạo `Spliterator` | 1 |
| `SplittableRandom` | Ngẫu nhiên nhanh, tách được cho nhiều luồng | 4 |
| `TreeMap` | Bảng tra luôn sắp theo khóa | 11 |
| `TreeSet` | Tập hợp luôn sắp thứ tự | 4 |
| `UUID` | Mã ngẫu nhiên không trùng | 19 |
| `WeakHashMap` | Bảng tra tự bỏ mục khi khóa không còn ai dùng | 1 |

## Nhiều luồng cùng chạy

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `AtomicBoolean` | Đúng/sai mà nhiều luồng đổi an toàn | 2 |
| `AtomicInteger` | Số đếm nhiều luồng tăng an toàn | 7 |
| `AtomicLong` | Số đếm lớn nhiều luồng tăng an toàn | 9 |
| `AtomicLongArray` | Mảng số nhiều luồng đổi an toàn | 2 |
| `AtomicReference` | Ô chứa một đối tượng, thay thế một phát | 1 |
| `BlockingQueue` | Hàng đợi mà bên lấy biết chờ khi trống | 1 |
| `Callable` | Một việc có trả về kết quả | 5 |
| `CancellationException` | Việc đã bị hủy | 1 |
| `CompletableFuture` | Kết quả sẽ có sau, gắn thêm được việc làm tiếp | 6 |
| `CompletionException` | Việc chạy sau bị lỗi | 1 |
| `ConcurrentHashMap` | Bảng tra nhiều luồng dùng chung an toàn | 11 |
| `Condition` | Chờ tới khi có người báo | 1 |
| `ExecutionException` | Việc giao cho luồng khác bị lỗi | 4 |
| `Executors` | Tạo sẵn các kiểu `ExecutorService` | 6 |
| `ExecutorService` | Nơi nhận việc và phân cho các luồng | 6 |
| `Future` | Kết quả sẽ có sau | 5 |
| `LinkedBlockingQueue` | Hàng đợi biết chờ | 2 |
| `Lock` | Khóa, mỗi lúc một luồng vào | 1 |
| `LockSupport` | Cho luồng ngủ và đánh thức nó | 1 |
| `ReadWriteLock` | Nhiều người đọc cùng lúc, người ghi phải một mình | 1 |
| `ReentrantLock` | Khóa mà luồng đang giữ vào lại được | 5 |
| `ReentrantReadWriteLock` | Khóa đọc ghi, vào lại được | 2 |
| `RejectedExecutionException` | Hết chỗ nên không nhận việc | 2 |
| `ScheduledExecutorService` | Chạy việc sau một khoảng, hoặc lặp lại | 3 |
| `ScheduledFuture` | Việc đã hẹn giờ, hủy được | 1 |
| `Semaphore` | Số chỗ có hạn, ai đến sau phải chờ | 3 |
| `ThreadLocalRandom` | Ngẫu nhiên riêng cho từng luồng | 2 |
| `ThreadPoolExecutor` | Một nhóm luồng dùng lại | 1 |
| `TimeoutException` | Chờ quá lâu | 1 |
| `TimeUnit` | Đơn vị thời gian | 22 |

## Hàm truyền như giá trị

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `BiConsumer` | Nhận hai thứ, không trả gì | 1 |
| `BiFunction` | Nhận hai thứ, trả một | 4 |
| `BiPredicate` | Nhận hai thứ, trả đúng/sai | 1 |
| `BooleanSupplier` | Không nhận gì, trả đúng/sai | 2 |
| `Consumer` | Nhận một thứ, không trả gì | 19 |
| `DoubleSupplier` | Trả một số thực | 1 |
| `DoubleUnaryOperator` | Số thực vào, số thực ra | 1 |
| `Function` | Một vào, một ra | 41 |
| `IntConsumer` | Nhận một số nguyên | 6 |
| `IntFunction` | Số nguyên vào, một thứ ra | 2 |
| `IntToDoubleFunction` | Số nguyên vào, số thực ra | 3 |
| `IntUnaryOperator` | Số nguyên vào, số nguyên ra | 2 |
| `LongConsumer` | Nhận một số nguyên lớn | 4 |
| `LongFunction` | Số nguyên lớn vào, một thứ ra | 2 |
| `LongPredicate` | Số nguyên lớn vào, đúng/sai ra | 4 |
| `LongSupplier` | Trả một số nguyên lớn | 1 |
| `Predicate` | Một vào, đúng/sai ra | 27 |
| `Supplier` | Không nhận gì, trả một thứ, chỉ tính khi được hỏi | 10 |
| `ToLongBiFunction` | Hai vào, số nguyên lớn ra | 1 |
| `ToLongFunction` | Một vào, số nguyên lớn ra | 5 |
| `UnaryOperator` | Vào và ra cùng kiểu | 5 |

## Mẫu chữ

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Matcher` | Đang dò mẫu trên một đoạn chữ | 10 |
| `MatchResult` | Một chỗ khớp với mẫu | 3 |
| `Pattern` | Mẫu chữ đã biên dịch | 25 |
| `PatternSyntaxException` | Mẫu viết sai | 1 |

## Xử lý theo dòng

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Collectors` | Cách gom kết quả: thành danh sách, bảng tra, nhóm | 58 |
| `IntStream` | Dòng số nguyên | 24 |
| `LongStream` | Dòng số nguyên lớn | 4 |
| `Stream` | Xử lý từng phần tử: lọc, đổi, gom | 83 |
| `StreamSupport` | Tạo `Stream` từ thứ tự viết | 1 |

## Nén

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `CheckedInputStream` | Vừa đọc vừa tính tổng kiểm | 1 |
| `Deflater` | Bộ nén | 2 |
| `GZIPInputStream` | Đọc file .gz | 1 |
| `ZipEntry` | Một file bên trong file zip | 3 |
| `ZipException` | File zip hỏng | 2 |
| `ZipFile` | Mở file zip để đọc | 2 |
| `ZipInputStream` | Đọc zip từ một dòng byte | 2 |
| `ZipOutputStream` | Ghi ra file zip | 2 |

## Mã hóa

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `SecretKeySpec` | Khóa mã hóa làm từ mảng byte | 1 |

## Đọc XML

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `XMLInputFactory` | Tạo bộ đọc XML | 1 |
| `XMLStreamConstants` | Mã các loại mảnh: thẻ mở, chữ, thẻ đóng | 1 |
| `XMLStreamException` | XML hỏng | 1 |
| `XMLStreamReader` | Đọc XML từng mảnh, không cần nạp cả file | 1 |

## Bộ tách từ

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `CharStreams` | Đưa chuỗi vào bộ tách từ | 1 |
| `Token` | Một từ đã tách ra | 1 |

## Cấu hình của TinkerPop

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `BaseConfiguration` | Một bộ cấu hình trống | 1 |
| `Configuration` | Các cặp tên và giá trị | 1 |

## Kafka

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `ByteArrayDeserializer` | Giữ nguyên byte, không đổi | 1 |
| `CloseOptions` | Cách đóng bộ đọc | 1 |
| `ConsumerConfig` | Tên các cài đặt của bộ đọc | 1 |
| `ConsumerRecord` | Một tin đọc được | 1 |
| `KafkaAdmin` | Tạo và xem chủ đề | 1 |
| `KafkaConsumer` | Bộ đọc tin | 1 |
| `KafkaException` | Lỗi chung của Kafka | 1 |
| `KafkaException` | Lỗi khi gửi qua Spring Kafka | 1 |
| `KafkaTemplate` | Gửi tin | 1 |
| `NewTopic` | Chủ đề Kafka sắp tạo | 1 |
| `OffsetAndMetadata` | Đã đọc tới đâu | 1 |
| `PartitionInfo` | Thông tin một ngăn của chủ đề | 1 |
| `ProducerListener` | Nghe kết quả gửi | 1 |
| `ProducerRecord` | Một tin sắp gửi | 1 |
| `RecordHeader` | Thông tin kèm theo một tin | 1 |
| `SaslConfigs` | Tên các cài đặt đăng nhập | 1 |
| `SslConfigs` | Tên các cài đặt mã hóa đường truyền | 1 |
| `TimeoutException` | Kafka không trả lời kịp | 1 |
| `TopicPartition` | Chủ đề và số ngăn | 1 |

## Tìm kiếm chữ (Lucene)

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Analyzer` | Cách cắt đoạn chữ thành từ | 1 |
| `ASCIIFoldingFilter` | Bỏ dấu, để gõ không dấu vẫn tìm ra | 2 |
| `BooleanQuery` | Ghép nhiều điều kiện tìm | 1 |
| `BoostQuery` | Tăng điểm cho một điều kiện | 1 |
| `CharTermAttribute` | Chữ của từ hiện tại | 2 |
| `FSDirectory` | Chỉ mục nằm trong một thư mục | 1 |
| `IndexSearcher` | Người đi tìm | 1 |
| `IndexWriter` | Ghi vào chỉ mục | 1 |
| `IndexWriterConfig` | Cách ghi | 1 |
| `KnnFloatVectorField` | Trường chứa vector | 1 |
| `KnnFloatVectorQuery` | Tìm vector gần nhất | 1 |
| `KnnVectorsFormat` | Cách lưu vector xuống đĩa | 1 |
| `KnnVectorsReader` | Đọc vector | 1 |
| `KnnVectorsWriter` | Ghi vector | 1 |
| `LeafReaderContext` | Một mảnh của chỉ mục | 1 |
| `LockObtainFailedException` | Có chương trình khác đang mở chỉ mục | 1 |
| `LowerCaseFilter` | Đổi về chữ thường | 2 |
| `Lucene104Codec` | Cách lưu file của bản Lucene đang dùng | 1 |
| `Lucene99HnswVectorsFormat` | Lưu vector thành mạng lưới để tìm gần đúng rất nhanh | 1 |
| `NumericDocValues` | Đọc số đi kèm tài liệu | 1 |
| `NumericDocValuesField` | Số đi kèm mỗi tài liệu, đọc nhanh | 1 |
| `Occur` | Điều kiện bắt buộc, nên có hay cấm | 1 |
| `Query` | Một câu tìm | 1 |
| `ReaderUtil` | Tìm mảnh chứa một tài liệu | 1 |
| `ScoreDoc` | Tài liệu tìm được và điểm | 1 |
| `SearcherManager` | Đổi sang bản chỉ mục mới mà không làm hỏng người đang tìm | 1 |
| `SegmentReadState` | Trạng thái khi mở một mảnh để đọc | 1 |
| `SegmentWriteState` | Trạng thái khi ghi một mảnh | 1 |
| `ShingleFilter` | Ghép các từ đứng cạnh nhau thành cụm | 1 |
| `StandardTokenizer` | Cắt từ theo chuẩn Unicode | 2 |
| `Store` | Có giữ nguyên văn hay chỉ để tìm | 1 |
| `StringField` | Chữ tìm nguyên cả cụm | 1 |
| `Term` | Một từ trong một trường | 1 |
| `TermQuery` | Tìm đúng một từ | 1 |
| `TextField` | Chữ được cắt thành từ để tìm | 1 |
| `Tokenizer` | Bước cắt đầu tiên | 1 |
| `TokenStream` | Dòng các từ đang cắt ra | 2 |
| `VectorSimilarityFunction` | Cách đo hai vector giống nhau | 1 |

## Đọc PDF

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `InvalidPasswordException` | PDF có mật khẩu | 1 |
| `Loader` | Mở file PDF | 1 |
| `PDDocument` | Một file PDF đã mở | 1 |
| `PDFTextStripper` | Lấy chữ ra khỏi PDF | 1 |

## Đồng thuận Raft (Ratis)

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `BaseStateMachine` | Khung để tự viết phần áp dụng thay đổi | 1 |
| `ByteString` | Dãy byte không sửa được | 1 |
| `ClientId` | Mã của bên gửi | 1 |
| `Division` | Phần của một nhóm trên máy này | 2 |
| `FileListSnapshotInfo` | Bản chụp gồm nhiều file | 1 |
| `GrpcConfigKeys` | Cài đặt phần mạng | 1 |
| `Log` | Cài đặt sổ chung | 1 |
| `LogEntryProto` | Một dòng trong sổ chung | 1 |
| `Message` | Nội dung gửi đi | 2 |
| `RaftClientReply` | Câu trả lời của cụm | 1 |
| `RaftClientRequest` | Yêu cầu gửi vào cụm | 2 |
| `RaftGroup` | Nhóm các máy | 1 |
| `RaftGroupId` | Mã của nhóm | 2 |
| `RaftLog` | Sổ chung trên máy này | 1 |
| `RaftPeer` | Một máy trong nhóm | 2 |
| `RaftPeerId` | Mã của máy | 2 |
| `RaftProperties` | Bộ cài đặt của Ratis | 1 |
| `RaftServer` | Phần chạy Raft trên máy này | 2 |
| `RaftServerConfigKeys` | Cài đặt của phần đó | 1 |
| `RaftStorage` | Thư mục chứa sổ | 1 |
| `Read` | Cài đặt việc đọc | 1 |
| `ResourceUnavailableException` | Cụm đang quá tải | 1 |
| `RoleInfoProto` | Máy này đang giữ vai gì | 1 |
| `Rpc` | Cài đặt liên lạc và thời gian chờ | 1 |
| `ServerRpcProto` | Thông tin liên lạc với một máy | 1 |
| `SetConfigurationRequest` | Yêu cầu đổi danh sách máy | 1 |
| `SizeInBytes` | Một dung lượng | 1 |
| `Snapshot` | Cài đặt việc chụp trạng thái | 1 |
| `SnapshotInfo` | Thông tin một bản chụp | 1 |
| `SnapshotManagementRequest` | Yêu cầu chụp lại trạng thái | 1 |
| `StartupOption` | Mở sổ cũ hay tạo sổ mới | 1 |
| `State` | Đang mở, đang chạy hay đã đóng | 1 |
| `TermIndex` | Nhiệm kỳ và số thứ tự của một dòng | 2 |
| `TimeDuration` | Một khoảng thời gian | 1 |
| `TransactionContext` | Một thay đổi đang đi qua cụm | 1 |
| `TransferLeadershipRequest` | Yêu cầu nhường vai chính | 1 |
| `UnsafeByteOperations` | Bọc mảng byte mà không chép lại | 1 |

## Ngôn ngữ Gremlin (TinkerPop)

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `AbstractStep` | Khung để tự viết một bước | 1 |
| `AbstractTraversalStrategy` | Khung để tự viết cách tối ưu | 1 |
| `AndP` | Hai điều kiện cùng đúng | 1 |
| `Cardinality` | Thuộc tính giữ một hay nhiều giá trị | 2 |
| `CloseableIterator` | Lấy từng phần tử, xong phải đóng | 2 |
| `Compare` | So sánh bằng, lớn hơn, nhỏ hơn | 2 |
| `ConnectiveP` | Điều kiện ghép | 1 |
| `Contains` | Nằm trong danh sách hay không | 2 |
| `CountGlobalStep` | Bước `count` | 1 |
| `DefaultVariableResolver` | Bản thay tham số có sẵn | 1 |
| `Direction` | Hướng ra, vào, cả hai | 3 |
| `Edge` | Cạnh | 3 |
| `EdgeOtherVertexStep` | Từ cạnh sang đầu bên kia | 1 |
| `EdgeVertexStep` | Từ cạnh sang đỉnh đầu hoặc cuối | 1 |
| `Element` | Đỉnh hoặc cạnh | 1 |
| `ElementHelper` | Tiện ích cho đỉnh và cạnh | 4 |
| `ElementMapStep` | Bước `elementMap` | 2 |
| `EmptyGraph` | Đồ thị rỗng để đọc câu mà chưa chạy | 1 |
| `FailException` | Câu có bước `fail` và đã chạy tới đó | 1 |
| `FastNoSuchElementException` | Báo hết phần tử, không tốn công ghi vết | 1 |
| `Features` | Đồ thị này làm được những gì | 1 |
| `FilterStep` | Khung của bước lọc | 1 |
| `Graph` | Cả đồ thị, nhìn từ phía Gremlin | 4 |
| `GraphComputer` | Chạy Gremlin trên toàn đồ thị, dự án không hỗ trợ | 1 |
| `GraphStep` | Bước `V()` hoặc `E()` | 2 |
| `GraphStepContract` | Phần chung của bước đó | 1 |
| `GraphTraversalSource` | Chữ `g` ở đầu mọi câu | 1 |
| `GremlinAntlrToJava` | Đổi câu Gremlin thành các bước chạy | 1 |
| `GremlinBaseVisitor` | Khung để đi qua cây cú pháp | 1 |
| `GremlinLexer` | Tách câu thành từ | 1 |
| `GremlinParser` | Dựng cây cú pháp | 1 |
| `GremlinParserException` | Câu Gremlin viết sai | 1 |
| `GremlinQueryParser` | Đọc cả câu trong một lời gọi | 1 |
| `GroupStep` | Bước `group` | 1 |
| `HasContainer` | Một điều kiện lọc: tên và cách so | 3 |
| `HasContainerHolder` | Bước có giữ điều kiện lọc | 2 |
| `HasStep` | Bước `has` | 2 |
| `IteratorUtils` | Tiện ích cho `Iterator` | 1 |
| `Metrics` | Số đo của một bước | 1 |
| `Mutating` | Bước có ghi dữ liệu | 1 |
| `NoOpBarrierStep` | Gom các thứ giống nhau lại cho nhanh | 2 |
| `OrderGlobalStep` | Bước `order` | 1 |
| `OrStep` | Bước `or` | 1 |
| `P` | Một điều kiện | 2 |
| `Path` | Đường đã đi qua | 1 |
| `ProjectStep` | Bước `project` | 1 |
| `PropertiesStep` | Bước `values`, `properties` | 2 |
| `Property` | Một thuộc tính | 3 |
| `PropertyMapStep` | Bước `valueMap` | 2 |
| `ProviderOptimizationStrategy` | Chỗ cho kho dữ liệu tự viết lại câu | 1 |
| `RangeGlobalStepContract` | Bước `limit`, `range` | 1 |
| `ReadWriting` | Bước vừa đọc vừa ghi | 1 |
| `Service` | Việc riêng gọi được bằng bước `call` | 1 |
| `ServiceFactory` | Nơi tạo ra việc đó | 1 |
| `ServiceRegistry` | Danh sách các việc đó | 1 |
| `Step` | Một bước của câu | 3 |
| `StringFactory` | Viết đỉnh, cạnh thành chữ | 2 |
| `SubgraphStep` | Bước `subgraph` | 1 |
| `T` | Các tên đặc biệt: mã, loại | 2 |
| `TailGlobalStepContract` | Bước `tail` | 1 |
| `Transaction` | Giao dịch, nhìn từ phía Gremlin | 1 |
| `Traversal` | Cả câu, gồm nhiều bước | 4 |
| `TraversalExplanation` | Lời giải thích cách chạy | 1 |
| `TraversalHelper` | Tiện ích thêm, bớt, thay bước | 1 |
| `TraversalInterruptedException` | Câu bị dừng giữa chừng | 1 |
| `TraversalMetrics` | Số đo của cả câu | 2 |
| `TraversalParent` | Bước chứa câu con | 1 |
| `TraversalStrategies` | Các cách viết lại câu cho nhanh | 1 |
| `Traverser` | Một thứ đang đi qua các bước | 1 |
| `ValueTraversal` | Bước nhỏ chỉ lấy một thuộc tính | 1 |
| `VariableResolver` | Thay tham số trong câu bằng giá trị | 0 |
| `VariableResolverException` | Thiếu tham số | 1 |
| `Vertex` | Đỉnh | 5 |
| `VertexComputing` | Bước cần chạy trên toàn đồ thị | 1 |
| `VertexProperty` | Thuộc tính của đỉnh | 2 |
| `VertexStepContract` | Bước `out`, `in`, `both` | 1 |

## Đọc Excel

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Cell` | Một ô | 1 |
| `ReadableWorkbook` | File Excel đã mở | 1 |
| `ReadingOptions` | Cách đọc | 1 |
| `Row` | Một dòng | 1 |
| `Sheet` | Một trang tính | 1 |
| `SheetVisibility` | Trang hiện hay ẩn | 1 |

## Kho khóa và giá trị (RocksDB)

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `BlockBasedTableConfig` | Cách xếp dữ liệu trong file: cỡ khối, bộ lọc | 1 |
| `BloomFilter` | Hỏi nhanh "chắc chắn không có", khỏi phải đọc đĩa | 1 |
| `BottommostLevelCompaction` | Có dồn cả tầng dưới cùng không | 1 |
| `Cache` | Vùng nhớ giữ những khối vừa đọc | 1 |
| `Checkpoint` | Chụp lại cả kho gần như ngay lập tức | 1 |
| `ColumnFamilyDescriptor` | Tên và cài đặt của một ngăn | 1 |
| `ColumnFamilyHandle` | Tay cầm của một ngăn đang mở | 6 |
| `ColumnFamilyOptions` | Cài đặt của ngăn | 1 |
| `CompactRangeOptions` | Cách dồn dữ liệu | 1 |
| `CompressionType` | Kiểu nén | 1 |
| `DBOptions` | Cài đặt cả kho | 1 |
| `FlushOptions` | Cách đẩy bộ nhớ xuống đĩa | 1 |
| `InfoLogLevel` | Ghi nhật ký nhiều hay ít | 1 |
| `LogFile` | File ghi trước của RocksDB | 1 |
| `LRUCache` | Bộ nhớ đệm bỏ thứ lâu không dùng trước | 1 |
| `Range` | Một khoảng khóa | 1 |
| `ReadOptions` | Cách đọc: ảnh chụp nào, có nạp vào bộ nhớ đệm không | 4 |
| `RocksDB` | Kho đang mở | 4 |
| `RocksDBException` | Lỗi từ kho | 6 |
| `RocksIterator` | Đi qua các khóa theo thứ tự | 4 |
| `SizeApproximationFlag` | Ước lượng dung lượng tính cả gì | 1 |
| `Slice` | Một đoạn byte, dùng làm mốc dừng | 2 |
| `Snapshot` | Ảnh chụp tại một thời điểm, người khác ghi cũng không ảnh hưởng | 1 |
| `Transaction` | Nhóm thay đổi cùng thành hoặc cùng hủy | 1 |
| `TransactionDB` | Kho có hỗ trợ giao dịch và khóa từng dòng | 4 |
| `TransactionDBOptions` | Cài đặt phần giao dịch | 1 |
| `TransactionOptions` | Cài đặt một giao dịch | 1 |
| `WriteBatch` | Gói nhiều lần ghi thành một | 2 |
| `WriteBufferManager` | Giới hạn bộ nhớ đệm ghi của mọi kho cộng lại | 1 |
| `WriteOptions` | Cách ghi: có chờ xuống đĩa không | 3 |

## Ghi nhật ký chương trình

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Logger` | Nơi ghi các dòng nhật ký | 25 |
| `LoggerFactory` | Tạo `Logger` cho một lớp | 25 |

## Gọi mô hình AI (Spring AI)

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `AnthropicCacheOptions` | Lựa chọn nhớ đệm phần đầu câu hỏi | 1 |
| `AnthropicCacheStrategy` | Nhớ đệm phần nào | 1 |
| `AnthropicChatModel` | Nói chuyện với Claude | 1 |
| `AnthropicChatOptions` | Lựa chọn khi gọi Claude | 1 |
| `AssistantMessage` | Lời của mô hình | 1 |
| `BeanOutputConverter` | Bảo mô hình trả JSON đúng kiểu Java rồi đọc lại | 1 |
| `ChatModel` | Mô hình trò chuyện, của hãng nào cũng được | 1 |
| `ChatModelMeterObservationHandler` | Đếm số chữ đã dùng | 1 |
| `ChatOptions` | Lựa chọn chung khi hỏi | 1 |
| `ChatResponse` | Câu trả lời | 1 |
| `Embedding` | Một vector | 1 |
| `EmbeddingModel` | Mô hình đổi chữ thành vector | 1 |
| `EmbeddingModelMeterObservationHandler` | Đếm số chữ đã dùng | 1 |
| `EmbeddingRequest` | Yêu cầu đổi | 1 |
| `FinishReasonCategory` | Vì sao mô hình dừng: xong, hết chỗ, từ chối | 1 |
| `Generation` | Một phương án trả lời | 1 |
| `Message` | Một lời trong cuộc nói chuyện | 1 |
| `OpenAiChatModel` | Nói chuyện với dịch vụ kiểu OpenAI, gồm cả Ollama | 1 |
| `OpenAiChatOptions` | Lựa chọn khi gọi | 1 |
| `OpenAiEmbeddingModel` | Đổi chữ thành vector | 1 |
| `OpenAiEmbeddingOptions` | Lựa chọn khi đổi | 1 |
| `Prompt` | Cả gói gửi cho mô hình | 1 |
| `SystemMessage` | Lời dặn chung cho mô hình | 1 |
| `UserMessage` | Lời của người dùng | 1 |

## Lõi Spring

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `ApplicationEventPublisher` | Phát sự kiện cho ai đang nghe | 11 |
| `Autowired` | Chọn constructor để dùng | 1 |
| `Bean` | Hàm tạo bean | 10 |
| `BeanUtils` | Tiện ích tạo đối tượng | 1 |
| `ClassPathResource` | File đóng gói cùng ứng dụng | 1 |
| `ClassUtils` | Tiện ích về lớp | 1 |
| `Component` | Để Spring tạo đối tượng | 102 |
| `Configuration` | Lớp chứa hàm tạo bean | 11 |
| `ContextRestartedEvent` | Ứng dụng được chạy tiếp sau khi tạm dừng | 1 |
| `DataSize` | Dung lượng, đọc được `20MB` | 5 |
| `DisposableBean` | Có hàm chạy khi ứng dụng tắt | 3 |
| `EventListener` | Hàm nghe sự kiện | 25 |
| `FileSystemUtils` | Chép, xóa cả thư mục | 5 |
| `MethodParameter` | Thông tin một tham số của hàm | 2 |
| `NestedExceptionUtils` | Tìm lỗi gốc nằm trong cùng | 1 |
| `ObjectProvider` | Xin một bean có thể không có | 1 |
| `Order` | Thứ tự chạy | 3 |
| `Ordered` | Các mức thứ tự | 3 |
| `Qualifier` | Chọn bean theo tên | 1 |
| `Resource` | Một file, ở đâu cũng được | 1 |
| `Service` | Như trên, dành cho lớp nghiệp vụ | 48 |
| `SmartLifecycle` | Tự quyết lúc nào bật, lúc nào tắt | 2 |
| `Value` | Lấy một cài đặt | 19 |

## Spring Boot

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `ApplicationReadyEvent` | Ứng dụng đã sẵn sàng nhận yêu cầu | 2 |
| `ConditionalOnBooleanProperty` | Chỉ tạo khi cài đặt bật | 10 |
| `ConfigurationProperties` | Gom một nhóm cài đặt vào record | 4 |
| `ConfigurationPropertiesScan` | Tự tìm các record cài đặt | 1 |
| `DataSourceProperties` | Cài đặt kết nối SQL | 1 |
| `DefaultValue` | Giá trị khi không đặt | 3 |
| `EnableConfigurationProperties` | Đăng ký một record cài đặt | 3 |
| `Health` | Khỏe hay không, kèm chi tiết | 1 |
| `HealthIndicator` | Góp một mục vào trang sức khỏe | 1 |
| `JsonMapperBuilderCustomizer` | Chỉnh cách đọc viết JSON chung | 1 |
| `SpringApplication` | Khởi động ứng dụng | 1 |
| `SpringBootApplication` | Bật Spring Boot cho cả ứng dụng | 1 |

## Lỗi SQL

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `DataIntegrityViolationException` | Vi phạm ràng buộc của bảng | 1 |
| `DuplicateKeyException` | Trùng khóa duy nhất | 1 |

## Spring Data

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Id` | Khóa chính | 28 |
| `JdbcAggregateTemplate` | Thêm, sửa khi cần nói rõ là thêm hay sửa | 1 |
| `ListCrudRepository` | Có sẵn `save`, `findById`, `findAll`, `deleteById`… | 28 |
| `MappedCollection` | Tập hợp nằm ở bảng con | 2 |
| `Modifying` | Câu SQL này đổi dữ liệu | 19 |
| `Query` | Tự viết câu SQL | 22 |
| `Table` | Record này là một bảng | 29 |

## Spring MVC

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `CacheControl` | Dặn trình duyệt nhớ đệm bao lâu | 2 |
| `ContentDisposition` | Tên file khi tải xuống | 3 |
| `DateTimeFormat` | Cách đọc ngày từ địa chỉ | 1 |
| `DeleteMapping` | Địa chỉ kiểu DELETE | 25 |
| `ErrorResponse` | Lỗi có sẵn mã HTTP | 1 |
| `ExceptionHandler` | Hàm bắt lỗi | 1 |
| `GetMapping` | Địa chỉ kiểu GET | 40 |
| `HandlerInterceptor` | Xen vào trước và sau controller | 2 |
| `HandlerMapping` | Tìm hàm ứng với địa chỉ | 2 |
| `HandlerMethod` | Hàm controller sắp được gọi | 2 |
| `HandlerMethodArgumentResolver` | Tự điền một kiểu tham số của controller | 2 |
| `HttpHeaders` | Phần đầu của yêu cầu hoặc câu trả lời | 6 |
| `HttpMessageConverter` | Đổi giữa Java và nội dung HTTP | 1 |
| `HttpMessageNotReadableException` | Thân yêu cầu không đọc được | 1 |
| `HttpMethod` | GET, POST… | 1 |
| `HttpStatus` | Mã trả lời như 404 | 11 |
| `InterceptorRegistry` | Đăng ký phần xen vào | 1 |
| `ISO` | Các mẫu ngày chuẩn | 1 |
| `MaxUploadSizeExceededException` | File tải lên quá lớn | 1 |
| `MediaType` | Kiểu nội dung như JSON | 11 |
| `MethodArgumentNotValidException` | Dữ liệu gửi lên không qua được phép kiểm | 1 |
| `ModelAndViewContainer` | Dữ liệu của trang, ở đây không dùng | 1 |
| `MultipartFile` | File người dùng tải lên | 1 |
| `NativeWebRequest` | Yêu cầu hiện tại | 1 |
| `OncePerRequestFilter` | Bộ lọc chạy đúng một lần mỗi yêu cầu | 4 |
| `PathResourceResolver` | Tìm file tĩnh theo địa chỉ | 1 |
| `PathVariable` | Lấy một phần địa chỉ | 40 |
| `PostMapping` | Địa chỉ kiểu POST | 34 |
| `PutMapping` | Địa chỉ kiểu PUT | 22 |
| `RequestAttributes` | Các giá trị gắn kèm yêu cầu | 3 |
| `RequestBody` | Đọc thân JSON | 32 |
| `RequestContextHolder` | Lấy yêu cầu hiện tại từ luồng | 4 |
| `RequestMapping` | Địa chỉ gốc | 41 |
| `RequestMappingHandlerMapping` | Danh sách mọi địa chỉ API | 1 |
| `RequestParam` | Lấy phần sau dấu `?` | 25 |
| `RequestPart` | Lấy file tải lên | 1 |
| `ResourceHandlerRegistry` | Đăng ký thư mục file tĩnh | 1 |
| `ResponseBodyAdvice` | Sửa câu trả lời trước khi gửi | 1 |
| `ResponseCookie` | Cookie gửi về trình duyệt | 1 |
| `ResponseEntity` | Câu trả lời kèm mã và phần đầu | 11 |
| `RestController` | Lớp nhận yêu cầu HTTP | 45 |
| `RestControllerAdvice` | Bọc quanh mọi controller | 2 |
| `ServerHttpRequest` | Yêu cầu, nhìn từ lớp bọc | 1 |
| `ServerHttpResponse` | Câu trả lời, nhìn từ lớp bọc | 1 |
| `ServletRequestAttributes` | Bản dùng cho servlet | 1 |
| `SseEmitter` | Gửi dần từng mẩu về trình duyệt | 3 |
| `StreamingResponseBody` | Gửi file lớn dần dần, không giữ hết trong bộ nhớ | 5 |
| `StringHttpMessageConverter` | Phần chuyên gửi chữ thô | 1 |
| `ViewControllerRegistry` | Địa chỉ nào ra trang nào | 1 |
| `WebDataBinderFactory` | Đổi chữ trong địa chỉ thành kiểu Java | 1 |
| `WebMvcConfigurer` | Chỉnh Spring MVC | 2 |
| `WebUtils` | Tiện ích, như tìm cookie | 1 |

## Spring Modulith

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `ApplicationModule` | Khai một module và những gì nó được gọi | 15 |
| `NamedInterface` | Mở một package con ra ngoài | 29 |

## Việc theo lịch

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `CronExpression` | Đọc biểu thức lịch như `0 0 2 * * *` | 1 |
| `EnableScheduling` | Bật các việc theo lịch | 1 |
| `Scheduled` | Hàm tự chạy theo chu kỳ | 8 |
| `SimpleAsyncTaskScheduler` | Bộ hẹn giờ dùng luồng ảo | 1 |
| `TaskScheduler` | Nơi hẹn giờ | 1 |
| `Trigger` | Tính lần chạy kế tiếp | 1 |

## Spring Security

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `AbstractAuthenticationToken` | Khung để tự viết một kiểu "đã đăng nhập" | 1 |
| `AbstractHttpConfigurer` | Dùng để tắt một phần có sẵn | 1 |
| `AccessDeniedException` | Không đủ quyền | 1 |
| `AesGcmBytesEncryptor` | Mã hóa AES có kiểm toàn vẹn | 1 |
| `Authentication` | Người đang gọi là ai | 5 |
| `AuthenticationConfiguration` | Lấy `AuthenticationManager` có sẵn | 1 |
| `AuthenticationException` | Đăng nhập không thành | 2 |
| `AuthenticationManager` | Nơi kiểm tên và mật khẩu | 2 |
| `AuthorizationDecision` | Cho qua hay không | 1 |
| `BytesEncryptor` | Mã hóa và giải mã byte | 1 |
| `DelegatingSecurityContextCallable` | Mang thông tin người dùng sang luồng khác | 1 |
| `EnableMethodSecurity` | Bật kiểm quyền trên hàm | 1 |
| `HttpSecurity` | Khai luật bảo mật cho HTTP | 3 |
| `HttpSessionSecurityContextRepository` | Nhớ người đăng nhập trong phiên | 1 |
| `IpAddressMatcher` | Địa chỉ IP có nằm trong dải không | 1 |
| `KeyGenerators` | Sinh chuỗi ngẫu nhiên an toàn | 1 |
| `NullSecurityContextRepository` | Không nhớ gì, mỗi yêu cầu tự chứng minh | 1 |
| `ObjectPostProcessor` | Chỉnh đối tượng Spring Security vừa tạo | 1 |
| `PasswordEncoder` | Băm mật khẩu và so lại | 2 |
| `PasswordEncoderFactories` | Tạo bộ băm mật khẩu mặc định | 1 |
| `PreAuthorize` | Điều kiện quyền trước khi vào hàm | 1 |
| `SecurityContext` | Chỗ giữ `Authentication` của yêu cầu này | 3 |
| `SecurityContextHolder` | Lấy chỗ đó ra từ luồng hiện tại | 4 |
| `SecurityContextHolderFilter` | Bộ lọc nạp người đăng nhập vào luồng | 1 |
| `SecurityContextRepository` | Nơi nhớ người đăng nhập | 2 |
| `SecurityFilterChain` | Dãy bộ lọc bảo mật | 1 |
| `User` | Người dùng kiểu có sẵn | 1 |
| `UserDetails` | Thông tin cần để kiểm mật khẩu | 1 |
| `UserDetailsService` | Tìm người dùng theo tên | 1 |
| `UsernameNotFoundException` | Không có tên này | 1 |
| `UsernamePasswordAuthenticationToken` | Tên và mật khẩu vừa gõ | 3 |

## Đăng nhập công ty (OIDC)

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `AuthorizationRequestRepository` | Nhớ yêu cầu đăng nhập đang dở | 1 |
| `ClientRegistration` | Thông tin ứng dụng này ở máy chủ định danh | 1 |
| `ClientRegistrations` | Tự lấy thông tin đó từ địa chỉ của máy chủ | 1 |
| `InMemoryClientRegistrationRepository` | Giữ sẵn trong bộ nhớ | 1 |
| `OAuth2AuthorizationRequest` | Yêu cầu đăng nhập gửi đi | 1 |
| `OAuth2AuthorizationRequestRedirectFilter` | Đưa người dùng sang trang công ty | 1 |
| `OAuth2AuthorizedClient` | Thẻ truy cập đã nhận từ máy chủ định danh | 1 |
| `OAuth2AuthorizedClientRepository` | Nhớ thẻ truy cập | 1 |
| `OAuth2LoginAuthenticationFilter` | Nhận người dùng quay về | 1 |
| `OidcUser` | Người dùng do máy chủ định danh xác nhận | 1 |
| `SupplierClientRegistrationRepository` | Chỉ lấy khi cần lần đầu | 1 |

## Thẻ JWT

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `BadJwtException` | Thẻ sai hoặc hết hạn | 1 |
| `Jwt` | Thẻ đã đọc | 1 |
| `JwtClaimValidator` | Kiểm một mục trong thẻ | 1 |
| `JwtDecoder` | Đọc và kiểm chữ ký thẻ | 1 |
| `JwtDecoderInitializationException` | Chưa lấy được khóa để kiểm | 1 |
| `JwtDecoders` | Tạo bộ đọc từ địa chỉ máy chủ | 1 |
| `JwtException` | Mọi lỗi về thẻ | 1 |
| `JwtIssuerValidator` | Thẻ có đúng do máy chủ đó cấp không | 1 |
| `JwtTypeValidator` | Kiểm loại thẻ | 1 |
| `JwtValidators` | Các phép kiểm có sẵn | 1 |
| `NimbusJwtDecoder` | Bộ đọc thẻ mặc định | 1 |
| `SupplierJwtDecoder` | Chỉ tạo bộ đọc khi cần lần đầu | 1 |

## Giao dịch SQL

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `Transactional` | Cả hàm nằm trong một giao dịch | 26 |
| `TransactionalEventListener` | Nghe sự kiện, chờ chốt xong | 6 |
| `TransactionException` | Lỗi khi mở hoặc chốt giao dịch | 1 |
| `TransactionPhase` | Trước hay sau khi chốt | 1 |
| `TransactionSynchronization` | Việc làm khi giao dịch kết thúc | 2 |
| `TransactionSynchronizationManager` | Đăng ký việc đó với giao dịch đang mở | 3 |
| `TransactionTemplate` | Mở giao dịch cho đúng một đoạn mã | 7 |

## JSON (Jackson)

| Kiểu | Để làm gì | Số file dùng |
|---|---|---|
| `DeserializationFeature` | Lựa chọn khi đọc JSON | 1 |
| `EnumFeature` | Cách đọc viết enum | 1 |
| `JacksonException` | JSON hỏng hoặc sai kiểu | 7 |
| `JsonMapper` | Đọc và viết JSON | 28 |
| `JsonNode` | Một mẩu JSON chưa đổi thành kiểu Java | 4 |
| `LocalDateTimeSerializer` | Viết ngày giờ ra JSON | 1 |
| `MappingIterator` | Đọc dần từng phần tử trong mảng JSON lớn | 1 |
| `SimpleModule` | Thêm cách đọc viết cho kiểu riêng | 1 |
| `TypeReference` | Nói rõ kiểu có `<…>` khi đọc | 3 |
