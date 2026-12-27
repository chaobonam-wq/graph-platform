# Mọi chức năng, và mã của chúng ở đâu

Trang này đi hết các màn hình, mỗi màn hình trả lời ba câu:

1. **Để làm gì**, dành cho người dùng.
2. **Làm được những việc nào**, tới từng nút đáng kể.
3. **Mã ở đâu**, dành cho người sửa: thư mục giao diện, lớp Java nhận yêu cầu, trang giải thích từng dòng.

Muốn xem cách thao tác từng bước có hình thì đọc [Hướng dẫn theo từng chức năng](huong-dan.md). Muốn tra đủ 199 địa chỉ API thì mở [Tra tên file và địa chỉ API](ma-nguon/tra-cuu.md#địa-chỉ-api).

Trong bảng, `{g}` là viết tắt của `/api/v1.3/graphspaces/{không gian}/graphs/{đồ thị}`, `{s}` là `/api/v1.3/graphspaces/{không gian}`. Thư mục giao diện tính từ `graph-ui/src/`.

## 1. Khu Tra cứu

Dành cho người chỉ cần xem và hỏi. Không cần biết câu lệnh nào.

### Trang chủ

- **Để làm gì.** Nơi đáp xuống sau khi đăng nhập: gõ một cái tên là tìm được ngay, mở lại việc vừa làm.
- **Làm được.** Tìm nhanh; bấm một câu hỏi gợi ý; mở lại câu truy vấn gần đây; đi tới việc hay dùng; chọn đồ thị khác.
- **Mã.** Giao diện `modules/navigation`. Dữ liệu lấy từ [`ExploreController`](ma-nguon/query/hop-dong.md#explorecontrollerjava), [`QueryController.history`](ma-nguon/query/hop-dong.md#querycontrollerhistory) và [`GraphController`](ma-nguon/catalog/dich-vu.md#graphcontrollerjava).

### Tìm dữ liệu

- **Để làm gì.** Gõ tên, xem hồ sơ của một người hay một vật, và nó nối với những gì.
- **Làm được.**

| Việc | Ghi chú | Phía máy chủ |
|---|---|---|
| Tìm theo tên | Có dấu hay không dấu đều ra. Lọc được theo loại | `GET {g}/search`, [`NameSearch`](ma-nguon/query/lich-su.md#namesearchjava) |
| Xem hồ sơ | Mọi thuộc tính, các quan hệ gom theo loại, mỗi loại kèm tổng số | `GET {g}/surroundings`, [`ExploreController.surroundings`](ma-nguon/query/hop-dong.md#explorecontrollersurroundings) |
| Dòng thời gian | Xếp các quan hệ có ngày tháng theo thứ tự thời gian | Tính ở giao diện |
| Bản đồ quan hệ | Vẽ vị trí của mục này giữa những mục liên quan | Tính ở giao diện |
| Tìm mục giống | Giống về quan hệ, hoạt động, hay đặc điểm; kèm lời giải thích vì sao giống | `GET {g}/algorithms/similar`, [`SimilarService`](ma-nguon/algorithm/dich-vu.md#similarservicejava) |
| Hỏi AI về mục này | Trò chuyện ngay bên cạnh hồ sơ | `POST {g}/answers/stream`, [`AnswerService`](ma-nguon/ai/tra-loi.md#answerservicejava) |

- **Mã.** Giao diện `pages/Explore`. Trang mã: [Lịch sử, câu đã lưu và tìm nhanh](ma-nguon/query/lich-su.md), [Vector và tìm mục giống](ma-nguon/algorithm/giong-nhau.md).

### Hỏi đáp

- **Để làm gì.** Hỏi bằng tiếng Việt, nhận câu trả lời có dẫn nguồn.
- **Làm được.** Chọn trả lời dựa vào đồ thị, tài liệu, cả hai, hoặc không dùng dữ liệu; hỏi nối tiếp câu trước; bấm `[1]` để mở nguồn; xem câu truy vấn máy đã chạy; dừng giữa chừng; bắt đầu cuộc trò chuyện mới.
- **Phía máy chủ.** `POST {g}/answers/stream` gửi câu trả lời về dần từng chữ. [`AnswerService`](ma-nguon/ai/tra-loi.md#answerservicejava) điều phối: tìm tên người, vật được nhắc tới, viết câu truy vấn, tìm trong tài liệu, trộn lại, rồi mới gọi mô hình.
- **Mã.** Giao diện `pages/Ai`. Trang mã: [Trả lời câu hỏi](ma-nguon/ai/tra-loi.md), [Viết câu truy vấn từ câu hỏi](ma-nguon/ai/viet-cau.md). Kiến thức: [Bài 10](hoc/10-ai.md).

## 2. Khu Dữ liệu

### Danh sách đồ thị

- **Để làm gì.** Quản lý các đồ thị và không gian chứa chúng.
- **Làm được.**

| Việc | Ghi chú | Phía máy chủ |
|---|---|---|
| Tạo đồ thị | Trống, hoặc theo một mẫu cấu trúc có sẵn | [`GraphService`](ma-nguon/catalog/dich-vu.md#graphservicejava) |
| Nạp dữ liệu mẫu | Ba bộ: Truyện Kiều, phim ảnh, người và phần mềm | `POST {g}/sample`, [`SampleController`](ma-nguon/ingest/ra-ngoai.md#samplecontrollerjava) |
| Nhân bản | Chỉ cấu trúc, hoặc cả dữ liệu. Bản gốc vẫn dùng bình thường trong lúc chép | `POST {g}/clone` |
| Đổi tên hiển thị, đặt làm mặc định | | `PUT {g}`, `POST {g}/default` |
| Xóa trắng | Thay kho mới, mất cả cấu trúc | `POST {g}/clear` |
| Xóa | Thu hồi luôn quyền đã cấp riêng, dừng việc đang chạy | `DELETE {g}` |
| Gửi thay đổi ra Kafka | Tắt, chỉ báo ID, hoặc kèm thuộc tính | `PUT {g}/changes`, [`ChangeController`](ma-nguon/ingest/ra-ngoai.md#changecontrollerjava) |
| Quản lý không gian | Tạo, sửa, giới hạn số đồ thị, xóa | [`SpaceController`](ma-nguon/catalog/dich-vu.md#spacecontrollerjava) |

- **Mã.** Giao diện `pages/Graph`, `pages/GraphSpace`. Trang mã: [Dịch vụ của catalog](ma-nguon/catalog/dich-vu.md), [Luật và bảng](ma-nguon/catalog/luat-va-bang.md).

### Cấu trúc của một đồ thị

Mở một đồ thị rồi vào phần cấu trúc.

- **Để làm gì.** Khai báo trong đồ thị được có những gì.
- **Làm được.** Thêm, sửa, xóa **thuộc tính**, **loại đỉnh**, **loại cạnh**, **chỉ mục**; xem cấu trúc dưới dạng hình; chạy và tải về câu lệnh cấu trúc; chọn màu, hình và chữ hiện trên đỉnh.
- **Vài lựa chọn đáng biết.**

| Lựa chọn | Nghĩa |
|---|---|
| Cách đặt mã của đỉnh | Theo khóa chính, tự sinh, hoặc người dùng tự đặt |
| Cho nối nhiều lần | An chuyển tiền cho Bình mỗi tháng: cần một thuộc tính để phân biệt các lần |
| Loại cạnh cha | "Họ hàng" gom "là bố của" và "là vợ của" |
| Thời hạn sống | Hết hạn thì tự biến mất |
| Cách gộp | Ghi thêm vào giá trị đang có: cộng dồn, lấy lớn hơn, nối danh sách |
| Loại chỉ mục | Bằng nhau, khoảng, tìm theo từ, không trùng |

- **Mã.** Giao diện `pages/GraphDetail`, `pages/Meta`. Luật ở [`SchemaDraft`](ma-nguon/schema/luat.md#schemadraftjava), dịch vụ ở [`SchemaService`](ma-nguon/schema/dich-vu.md#schemaservicejava). Trang mã: [Luật khi đổi schema](ma-nguon/schema/luat.md). Luật SCH-1 tới SCH-19 ở [Đặc tả](dac-ta.md).

### Mẫu cấu trúc

- **Để làm gì.** Cất một cấu trúc để tạo nhiều đồ thị giống nhau.
- **Làm được.** Tạo, sửa, xóa mẫu; mẫu là một đoạn câu lệnh cấu trúc.
- **Mã.** Giao diện `pages/Schema`, máy chủ [`SchemaTemplateController`](ma-nguon/schema/dich-vu.md#schematemplatecontrollerjava), [`SchemaScript`](ma-nguon/schema/kich-ban.md#schemascriptjava). Trang mã: [Kịch bản schema và mẫu](ma-nguon/schema/kich-ban.md).

### Nhập dữ liệu

- **Để làm gì.** Đưa dữ liệu có sẵn vào đồ thị.
- **Bốn con đường.**

| Đường | Hợp khi | Phía máy chủ |
|---|---|---|
| Nhập nhanh một file | Có một bảng Excel hoặc CSV | [`DatasourceController`](ma-nguon/ingest/nguon-khai-bao.md#datasourcecontrollerjava), rồi [`ImportController`](ma-nguon/ingest/viec-nhap.md#importcontrollerjava) |
| Nhập cả bộ file | Nhiều file, hoặc một Excel nhiều trang, máy chỉ ra cột nào khớp bảng nào, bạn chọn cột nào là quan hệ | `POST {g}/imports/files/plan`, [`FileImportController`](ma-nguon/ingest/tu-bang.md#fileimportcontrollerjava) |
| Dựng từ cơ sở dữ liệu | Có sẵn PostgreSQL, MySQL, SQL Server, Oracle | `POST {g}/imports/database/plan`, [`DatabaseImportController`](ma-nguon/ingest/tu-bang.md#databaseimportcontrollerjava) |
| Tự khai báo việc nhập | Đã quen, cần kiểm soát từng cột | [`ImportService`](ma-nguon/ingest/viec-nhap.md#importservicejava) |

- **Với một việc nhập, làm được.** Chạy, dừng, chạy tiếp từ chỗ dở; đặt lịch; chỉ lấy dữ liệu mới; chạy suốt với Kafka; chọn cách xử lý khi gặp mục đã có (sửa, thay, giữ nguyên, cộng dồn…); đổi chữ trong ô; tải về **các dòng hỏng** kèm lý do, sửa rồi nhập lại.
- **Lấy dữ liệu ra.** Xuất mọi đỉnh hoặc cạnh của một loại thành CSV: [`ExportController`](ma-nguon/ingest/ra-ngoai.md#exportcontrollerjava).
- **Mã.** Giao diện `pages/Ingest`. Trang mã: [Việc nhập và lịch chạy](ma-nguon/ingest/viec-nhap.md), [Nạp vào đồ thị](ma-nguon/ingest/nap.md), [Tự dựng đồ thị từ bảng SQL](ma-nguon/ingest/tu-bang.md). Kiến thức: [Bài 9](hoc/09-du-lieu.md).

### Nguồn dữ liệu

- **Để làm gì.** Khai báo dữ liệu nằm ở đâu, dùng lại cho nhiều việc nhập.
- **Năm loại nguồn.** File (Excel, CSV, JSON), cơ sở dữ liệu, Kafka, HDFS, và một đồ thị khác trong hệ thống.
- **Làm được.** Tạo, sửa, xóa; xem thử vài dòng đầu trước khi lưu; lấy danh sách bảng; đọc cả bảng hoặc theo một câu `SELECT`.
- **An toàn.** Mật khẩu được mã hóa khi lưu. Máy chủ chỉ nối tới những địa chỉ người vận hành đã cho phép: [`AllowedHosts`](ma-nguon/ingest/noi-nguon.md#allowedhostsjava).
- **Mã.** Trang mã: [Khai báo nguồn dữ liệu](ma-nguon/ingest/nguon-khai-bao.md), [Nối tới từng loại nguồn](ma-nguon/ingest/noi-nguon.md).

### Tài liệu

- **Để làm gì.** Tải văn bản lên để hỏi, hoặc để dựng thành đồ thị.
- **Làm được.** Tải lên file chữ hoặc PDF; tìm thử trong nội dung; tính vector còn thiếu để tìm theo nghĩa; đưa sang dựng đồ thị; xóa.
- **Phía máy chủ.** [`DocumentService`](ma-nguon/ai/tai-lieu.md#documentservicejava) cắt văn bản thành đoạn, cất vào SQL, và lập chỉ mục bằng Lucene để tìm theo từ lẫn theo nghĩa.
- **Mã.** Trang mã: [Tài liệu và tìm trong tài liệu](ma-nguon/ai/tai-lieu.md).

### Dựng đồ thị bằng AI

- **Để làm gì.** Từ một đoạn văn, AI đề xuất đỉnh và cạnh, **bạn duyệt** rồi mới ghi.
- **Làm được.** Dán văn bản hoặc chọn tài liệu; dặn thêm; nhờ AI gợi ý cấu trúc khi đồ thị chưa có; xem câu làm căn cứ của từng mục; nhận, loại, sửa từng mục hoặc nhận tất cả; đọc tiếp khi bị dừng.
- **Phía máy chủ.** [`ExtractTask`](ma-nguon/ai/rut-trich.md#extracttaskjava) cho mô hình đọc từng đoạn ở nền, [`ProposalService`](ma-nguon/ai/rut-trich.md#proposalservicejava) giữ đề xuất và ghi những mục đã nhận.
- **Mã.** Trang mã: [Rút đỉnh, cạnh từ văn bản](ma-nguon/ai/rut-trich.md).

## 3. Khu Phân tích

### Truy vấn đồ thị

- **Để làm gì.** Viết câu lệnh, hoặc hỏi bằng lời để AI viết hộ, rồi xem kết quả bằng hình, bảng hay JSON.
- **Làm được.**

| Nhóm | Việc |
|---|---|
| Viết câu | Cypher hoặc Gremlin, có tô màu và gợi ý; hỏi bằng lời để AI viết; tham số; lưu câu hay dùng |
| Chạy | Chạy ngay (30 giây) hoặc chạy nền (10 phút); dừng; xem cách chạy bằng `EXPLAIN` và `PROFILE` |
| Xem | Hình 2D, hình 3D, bảng, JSON; lịch sử những lần chạy |
| Trên hình | Mở rộng một đỉnh; lọc; đổi cách sắp xếp; đổi màu, hình; thống kê; chọn nhiều; xóa trắng |
| Sửa | Thêm đỉnh, thêm cạnh vào hoặc ra, sửa thuộc tính, xóa |
| Lấy ra | Xuất hình thành ảnh PNG hoặc JSON, nhập lại từ JSON |

- **Phía máy chủ.** [`QueryController`](ma-nguon/query/hop-dong.md#querycontrollerjava) nhận câu, [`QueryService`](ma-nguon/query/hop-dong.md#queryservicejava) áp giới hạn và ghi lịch sử, [`CypherEngine`](ma-nguon/query/cu-phap.md#cypherenginejava) hoặc [`GremlinEngine`](ma-nguon/query/gremlin.md#gremlinenginejava) chạy. Sửa trên hình đi qua [`VertexController`](ma-nguon/graphdata/dich-vu.md#vertexcontrollerjava) và [`EdgeController`](ma-nguon/graphdata/dich-vu.md#edgecontrollerjava).
- **Mã.** Giao diện `modules/analysis`. Trang mã: [cả module query](ma-nguon/query.md). Kiến thức: [Bài 7](hoc/07-truy-van.md).

#### Cypher viết được gì

| Nhóm | Có |
|---|---|
| Đọc | `MATCH`, `OPTIONAL MATCH`, `WHERE`, `WITH`, `UNWIND`, `RETURN`, `DISTINCT`, `ORDER BY`, `SKIP`, `LIMIT`, `UNION`, `CALL { }` |
| Ghi | `CREATE`, `MERGE` kèm `ON CREATE SET` và `ON MATCH SET`, `SET`, `REMOVE`, `DELETE`, `DETACH DELETE`, `FOREACH` |
| Đường đi | Nhiều bước `*1..3`, `shortestPath`, `allShortestPaths`, đặt tên cho đường đi |
| Kiểm mẫu | `EXISTS { }`, `COUNT { }` |
| Danh sách | `[x IN … WHERE … \| …]`, `all`, `any`, `none`, `single`, `reduce` |
| Gộp | `count`, `sum`, `avg`, `min`, `max`, `collect` |
| Chữ | `toUpper`, `toLower`, `trim`, `ltrim`, `rtrim`, `substring`, `left`, `right`, `replace`, `split`, `reverse` |
| Số | `abs`, `sign`, `round`, `ceil`, `floor`, `sqrt`, `exp`, `log`, `sin`, `cos`, `tan`, `asin`, `acos`, `atan`, `pi`, `e`, `rand` |
| Đỉnh, cạnh, đường đi | `id`, `elementId`, `labels`, `type`, `properties`, `keys`, `startNode`, `endNode`, `nodes`, `relationships`, `length` |
| Danh sách và đổi kiểu | `size`, `isEmpty`, `head`, `last`, `tail`, `range`, `coalesce`, `toString`, `toInteger`, `toFloat`, `toBoolean` |
| Ngày giờ | `date`, `datetime`, `localdatetime`, `timestamp` |
| Riêng của dự án | `search(n.tên, 'nguyen')`: tìm theo từ, không phân biệt dấu |

Chưa có: `LOAD CSV`, nhiều loại trên một đỉnh. Những chỗ khác Neo4j được ghi ở [Đặc tả, mục query](dac-ta.md#36-query-truy-vấn).

### Thuật toán đồ thị

- **Để làm gì.** Trả lời những câu hỏi mà một câu truy vấn không trả lời nổi.
- **Làm được.** Tìm thuật toán theo tên; điền tham số bằng ô chọn; xem kết quả bằng hình hoặc bảng xếp hạng; tải CSV; xem lại 20 lần chạy gần nhất; bật hiện điểm số ngay trên đỉnh để dùng trong Cypher.
- **Mã.** Giao diện `modules/algorithm`; danh sách ở `algorithmsForm/algorithms.js`. Máy chủ [`AlgorithmController`](ma-nguon/algorithm/dich-vu.md#algorithmcontrollerjava), [`AlgorithmService`](ma-nguon/algorithm/dich-vu.md#algorithmservicejava).

#### 25 thuật toán đi từ vài đỉnh, có kết quả ngay

| Trên màn hình | Trả lời điều gì | Tên trong API | Mã |
|---|---|---|---|
| Đỉnh cách đúng k bước (K-out) | Những đỉnh cách đỉnh bắt đầu đúng chừng này bước | `kout_post` | [`Neighborhood`](ma-nguon/algorithm/tu-vai-dinh.md#neighborhoodjava) |
| Đỉnh trong vòng k bước (K-neighbor) | Mọi đỉnh cách đỉnh bắt đầu không quá chừng này bước | `kneighbor_post` | [`Neighborhood`](ma-nguon/algorithm/tu-vai-dinh.md#neighborhoodjava) |
| Hàng xóm chung (Same neighbors) | Những đỉnh nối với cả hai đỉnh này | `sameNeighbors` | [`CommonNeighbors`](ma-nguon/algorithm/tu-vai-dinh.md#commonneighborsjava) |
| Hàng xóm chung của nhiều cặp | Tìm hàng xóm chung cho nhiều cặp trong một lần chạy | `sameneighborsbatch` | [`CommonNeighbors`](ma-nguon/algorithm/tu-vai-dinh.md#commonneighborsjava) |
| Vùng quanh một nhóm đỉnh (Egonet) | Các đỉnh quanh một nhóm, cùng mọi cạnh nối chúng với nhau | `egonet` | [`Neighborhood`](ma-nguon/algorithm/tu-vai-dinh.md#neighborhoodjava) |
| Đường ngắn nhất (Shortest path) | Một đường ít cạnh nhất giữa hai đỉnh | `shortestPath` | [`UnweightedPaths`](ma-nguon/algorithm/tu-vai-dinh.md#unweightedpathsjava) |
| Mọi đường ngắn nhất (All shortest paths) | Mọi đường cùng ít cạnh nhất giữa hai đỉnh | `allshortestpaths` | [`UnweightedPaths`](ma-nguon/algorithm/tu-vai-dinh.md#unweightedpathsjava) |
| Đường nhẹ nhất theo trọng số (Weighted shortest path) | Đường có tổng trọng số nhỏ nhất, chẳng hạn quãng đường hay chi phí | `weightedshortestpath` | [`WeightedPaths`](ma-nguon/algorithm/tu-vai-dinh.md#weightedpathsjava) |
| Từ một đỉnh tới các đỉnh gần nhất (Single source shortest path) | Những đỉnh gần đỉnh bắt đầu nhất, và đường tới từng đỉnh | `singlesourceshortestpath` | [`WeightedPaths`](ma-nguon/algorithm/tu-vai-dinh.md#weightedpathsjava) |
| Đường ngắn nhất trong một nhóm đỉnh (Multi-node shortest path) | Đường ngắn nhất giữa từng cặp trong một nhóm đỉnh | `multinodeshortestpath` | [`UnweightedPaths`](ma-nguon/algorithm/tu-vai-dinh.md#unweightedpathsjava) |
| Mọi đường giữa hai đỉnh (All paths) | Mọi cách đi từ đỉnh này tới đỉnh kia trong chừng này bước, không qua đỉnh nào hai lần | `paths` | [`UnweightedPaths`](ma-nguon/algorithm/tu-vai-dinh.md#unweightedpathsjava) |
| Đường đi giữa hai nhóm đỉnh | Từ mỗi đỉnh của nhóm đầu tới mỗi đỉnh của nhóm sau | `advancedPaths` | [`UnweightedPaths`](ma-nguon/algorithm/tu-vai-dinh.md#unweightedpathsjava) |
| Đường đi theo từng bước (Customized paths) | Mỗi bước có loại cạnh và điều kiện riêng, và xếp được các đường theo trọng số | `customizedpaths` | [`PatternPaths`](ma-nguon/algorithm/tu-vai-dinh.md#patternpathsjava) |
| Đường đi theo mẫu tới đích (Template paths) | Đi từ nhóm này tới nhóm kia theo từng bước. Một bước có thể lặp lại | `templatepaths` | [`PatternPaths`](ma-nguon/algorithm/tu-vai-dinh.md#patternpathsjava) |
| Chỗ gặp nhau của hai đỉnh (Crosspoints) | Những đỉnh mà cả hai phía cùng đi tới được khi theo cùng một chiều cạnh | `crosspoints` | [`RingsAndRays`](ma-nguon/algorithm/tu-vai-dinh.md#ringsandraysjava) |
| Chỗ gặp nhau theo mẫu (Customized crosspoints) | Những đỉnh mà đỉnh bắt đầu nào cũng tới được theo một trong các mẫu | `customizedcrosspoints` | [`PatternPaths`](ma-nguon/algorithm/tu-vai-dinh.md#patternpathsjava) |
| Vòng khép kín (Rings) | Những đường đi vòng rồi trở lại chỗ cũ | `rings` | [`RingsAndRays`](ma-nguon/algorithm/tu-vai-dinh.md#ringsandraysjava) |
| Đường tỏa ra tới tận cùng (Rays) | Những đường đi mãi cho tới khi không còn đỉnh mới | `rays` | [`RingsAndRays`](ma-nguon/algorithm/tu-vai-dinh.md#ringsandraysjava) |
| Hai đỉnh giống nhau đến đâu (Jaccard) | Số hàng xóm chung chia cho tổng số hàng xóm của cả hai. Bằng 1 là hàng xóm giống hệt nhau | `jaccardSimilarity` | [`CommonNeighbors`](ma-nguon/algorithm/tu-vai-dinh.md#commonneighborsjava) |
| Những đỉnh giống nhất (Jaccard) | Những đỉnh có hàng xóm giống với đỉnh này nhất | `jaccardSimilarity_post` | [`CommonNeighbors`](ma-nguon/algorithm/tu-vai-dinh.md#commonneighborsjava) |
| Hai đỉnh gần gũi đến đâu (Adamic–Adar) | Hàng xóm chung càng ít quen người khác thì càng được nhiều điểm | `adamicadar` | [`CommonNeighbors`](ma-nguon/algorithm/tu-vai-dinh.md#commonneighborsjava) |
| Hai đỉnh gần gũi đến đâu (Resource Allocation) | Như Adamic–Adar, nhưng hàng xóm chung quen quá nhiều người thì điểm còn thấp hơn | `resourceallocation` | [`CommonNeighbors`](ma-nguon/algorithm/tu-vai-dinh.md#commonneighborsjava) |
| Đỉnh có chung nhiều hàng xóm (Fusiform) | Những đỉnh có phần lớn hàng xóm trùng nhau, chẳng hạn các cửa hàng có chung khách | `fusiformsimilarity` | [`Similarity`](ma-nguon/algorithm/tu-vai-dinh.md#similarityjava) |
| Gợi ý cho một đỉnh (PersonalRank) | Dùng cho cạnh nối hai loại đỉnh, chẳng hạn người và món hàng: đỉnh này có thể thích gì nữa | `personalrank` | [`PersonalizedRanking`](ma-nguon/algorithm/tu-vai-dinh.md#personalizedrankingjava) |
| Đỉnh đáng chú ý ở từng lớp (NeighborRank) | Chấm điểm các đỉnh ở từng lớp quanh đỉnh bắt đầu | `neighborrank` | [`PersonalizedRanking`](ma-nguon/algorithm/tu-vai-dinh.md#personalizedrankingjava) |

#### 32 thuật toán trên toàn đồ thị, chạy nền

| Trên màn hình | Trả lời điều gì | Tên trong API | Mã |
|---|---|---|---|
| Đỉnh được nhiều nơi trỏ tới (PageRank) | Đỉnh quan trọng là đỉnh được nhiều đỉnh quan trọng khác trỏ tới. Tổng điểm bằng 1 | `pagerank` | [`PageRank`](ma-nguon/algorithm/toan-do-thi.md#pagerankjava) |
| Đỉnh quan trọng với một đỉnh (Personalized PageRank) | Như PageRank nhưng nhìn từ một đỉnh: những đỉnh nào quan trọng nhất với nó | `ppr` | [`PageRank`](ma-nguon/algorithm/toan-do-thi.md#pagerankjava) |
| Số cạnh của đỉnh (Degree) | Mỗi đỉnh có bao nhiêu cạnh | `degree` | [`Centrality`](ma-nguon/algorithm/toan-do-thi.md#centralityjava) |
| Gần trung tâm (Closeness) | Điểm cao khi đi vài bước là tới được các đỉnh khác | `closeness_centrality` | [`Centrality`](ma-nguon/algorithm/toan-do-thi.md#centralityjava) |
| Cầu nối (Betweenness) | Điểm cao khi nhiều đường ngắn nhất phải đi qua đỉnh này | `betweenness_centrality` | [`Centrality`](ma-nguon/algorithm/toan-do-thi.md#centralityjava) |
| Lưu lượng đi qua (Stress) | Có bao nhiêu đường ngắn nhất đi qua đỉnh này. Như Betweenness, nhưng mỗi đường tính trọn một | `stress_centrality` | [`Centrality`](ma-nguon/algorithm/toan-do-thi.md#centralityjava) |
| Quen người quan trọng (Eigenvector) | Điểm cao khi hàng xóm của đỉnh cũng có điểm cao | `eigenvector_centrality` | [`Centrality`](ma-nguon/algorithm/toan-do-thi.md#centralityjava) |
| Nhóm gắn bó với nhau (Louvain) | Chia thành các nhóm có nhiều cạnh bên trong và ít cạnh nối ra ngoài | `louvain` | [`Louvain`](ma-nguon/algorithm/toan-do-thi.md#louvainjava) |
| Lan truyền nhãn (LPA) | Mỗi đỉnh theo nhóm mà đa số hàng xóm đang theo. Rất nhanh | `lpa` | [`LabelPropagation`](ma-nguon/algorithm/toan-do-thi.md#labelpropagationjava) |
| Nhóm chồng lên nhau (SLPA) | Như LPA, nhưng một đỉnh có thể thuộc nhiều nhóm | `slpa` | [`LabelPropagation`](ma-nguon/algorithm/toan-do-thi.md#labelpropagationjava) |
| Mảng liền nhau (WCC) | Các đỉnh nối được với nhau, không kể chiều cạnh, là một mảng | `wcc` | [`Components`](ma-nguon/algorithm/toan-do-thi.md#componentsjava) |
| Nhóm đi lại được với nhau (SCC) | Các đỉnh mà từ đỉnh nào cũng đi được tới mọi đỉnh kia theo đúng chiều cạnh | `scc` | [`Components`](ma-nguon/algorithm/toan-do-thi.md#componentsjava) |
| Nhóm gắn kết (K-core) | Phần còn lại sau khi bỏ dần những đỉnh có quá ít hàng xóm | `kcore` | [`Triangles`](ma-nguon/algorithm/toan-do-thi.md#trianglesjava) |
| Khoảng cách từ một đỉnh (SSSP) | Số cạnh ít nhất từ một đỉnh tới mọi đỉnh khác theo chiều cạnh. -1 là không tới được | `sssp` | [`Distances`](ma-nguon/algorithm/duong-di-va-cau-truc.md#distancesjava) |
| Các đỉnh trong vòng k bước (K-out) | Mỗi đỉnh cách đỉnh bắt đầu mấy bước, trong giới hạn. -1 là xa hơn thế | `kout` | [`Distances`](ma-nguon/algorithm/duong-di-va-cau-truc.md#distancesjava) |
| Độ sâu (Depth) | Khoảng cách từ mỗi đỉnh tới đỉnh đứng đầu mảng của nó | `depth` | [`Distances`](ma-nguon/algorithm/duong-di-va-cau-truc.md#distancesjava) |
| Giống một đỉnh đến đâu (Jaccard) | So hàng xóm của một đỉnh với hàng xóm của mọi đỉnh khác | `jaccard` | [`Triangles`](ma-nguon/algorithm/toan-do-thi.md#trianglesjava) |
| Đếm tam giác (Triangle count) | Mỗi đỉnh nằm trong bao nhiêu tam giác | `triangle_count` | [`Triangles`](ma-nguon/algorithm/toan-do-thi.md#trianglesjava) |
| Hệ số gom cụm (Clustering coefficient) | Hàng xóm của một đỉnh có quen nhau không, từ 0 tới 1 | `clustering_coefficient` | [`Triangles`](ma-nguon/algorithm/toan-do-thi.md#trianglesjava) |
| Tìm vòng khép kín (Cycle detection) | Tìm những đường đi vòng về chỗ cũ, chẳng hạn tiền chuyển lòng vòng | `cycle_detection` | [`FilteredPaths`](ma-nguon/algorithm/duong-di-va-cau-truc.md#filteredpathsjava) |
| Lần theo dấu vết (Links) | Đi theo cạnh từ các đỉnh bắt đầu cho tới khi gặp đỉnh cần tìm, chẳng hạn lần theo dòng tiền | `links` | [`FilteredPaths`](ma-nguon/algorithm/duong-di-va-cau-truc.md#filteredpathsjava) |
| Tìm hình giống mẫu (Subgraph matching) | Tìm mọi chỗ trong đồ thị có hình giống mẫu | `subgraph_match` | [`SubgraphMatch`](ma-nguon/algorithm/duong-di-va-cau-truc.md#subgraphmatchjava) |
| Nhóm gắn bó, bản cải tiến (Leiden) | Như Louvain, nhưng bảo đảm nhóm nào cũng liền một mảng. Nên dùng cái này trước | `leiden` | [`LabelPropagation`](ma-nguon/algorithm/toan-do-thi.md#labelpropagationjava) |
| Nguồn tin tốt, chỗ chỉ dẫn tốt (HITS) | Nguồn tin tốt khi nhiều chỗ chỉ dẫn tốt trỏ tới; chỗ chỉ dẫn tốt khi trỏ tới nhiều nguồn tin tốt | `hits` | [`PageRank`](ma-nguon/algorithm/toan-do-thi.md#pagerankjava) |
| Đỉnh giữ mạng khỏi đứt (Articulation points) | Bỏ một đỉnh này đi thì phần quanh nó đứt rời. Con số là đứt thành mấy mảnh | `articulation_points` | [`CutPoints`](ma-nguon/algorithm/toan-do-thi.md#cutpointsjava) |
| Cạnh giữ mạng khỏi đứt (Bridges) | Bỏ một cạnh này đi thì hai đầu không còn đường tới nhau. Cạnh gây thiệt hại nhiều nhất đứng trước | `bridges` | [`CutPoints`](ma-nguon/algorithm/toan-do-thi.md#cutpointsjava) |
| Đỉnh nào giống đỉnh nào (Node similarity) | Với mỗi đỉnh, tìm những đỉnh có hàng xóm gần giống hệt, chẳng hạn các khách mua cùng những món hàng | `node_similarity` | [`Similarities`](ma-nguon/algorithm/duong-di-va-cau-truc.md#similaritiesjava) |
| Chung nhiều hàng xóm (Fusiform similarity) | Với mỗi đỉnh nhiều hàng xóm, tìm những đỉnh có chung phần lớn số hàng xóm đó | `fusiform_similarity` | [`Embedding`](ma-nguon/algorithm/giong-nhau.md#embeddingjava) |
| Thống kê tổng quan (Subgraph stat) | Lớn cỡ nào, dày hay thưa, có mấy mảng rời nhau. Nên xem cái này đầu tiên | `subgraph_stat` | [`GraphSummary`](ma-nguon/algorithm/duong-di-va-cau-truc.md#graphsummaryjava) |
| Bộ khung nhẹ nhất (Minimum spanning tree) | Ít cạnh nhất và rẻ nhất mà mọi đỉnh vẫn nối được với nhau, chẳng hạn cách kéo dây tốn ít nhất | `minimum_spanning_tree` | [`SpanningTree`](ma-nguon/algorithm/duong-di-va-cau-truc.md#spanningtreejava) |
| Đi ngẫu nhiên (Random walk) | Từ mỗi đỉnh đi ngẫu nhiên vài lượt và ghi lại đường đi. Dùng để chuẩn bị dữ liệu cho học máy | `random_walk` | [`RandomWalks`](ma-nguon/algorithm/duong-di-va-cau-truc.md#randomwalksjava) |
| Vector để tìm đỉnh giống nhau (FastRP) | Tính cho mỗi đỉnh một vector nói lên quan hệ, hoạt động và đặc điểm của nó. Xong thì mở một đỉnh ở Xem dữ liệu rồi bấm Tìm … giống | `fastrp` | [`Embedding`](ma-nguon/algorithm/giong-nhau.md#embeddingjava) |

### Tác vụ nền

- **Để làm gì.** Xem những việc lâu đang chạy tới đâu.
- **Làm được.** Xem tiến độ, kết quả, lý do hỏng; hủy; xóa việc đã xong.
- **Mã.** Giao diện `modules/asyncTasks`, máy chủ [`TaskController`](ma-nguon/task/tac-vu.md#taskcontrollerjava), [`TaskRunner`](ma-nguon/task/tac-vu.md#taskrunnerjava). Trang mã: [module task](ma-nguon/task/tac-vu.md).

## 4. Khu Quản trị

Chỉ hiện với người có quyền.

### Vận hành

| Thẻ | Xem và làm được gì | Phía máy chủ |
|---|---|---|
| Tổng quan | CPU, bộ nhớ, ổ đĩa, số yêu cầu mỗi giây, thời gian trả lời, tác vụ hỏng trong 24 giờ | [`MonitorService`](ma-nguon/operations/theo-doi.md#monitorservicejava) |
| Đồ thị | Dung lượng, số đỉnh, số cạnh từng đồ thị; dọn kho | [`MonitorController.graphs`](ma-nguon/operations/theo-doi.md#monitorcontrollergraphs) |
| Đang chạy | Câu và tác vụ đang chạy, dừng được từng cái | [`MonitorController.running`](ma-nguon/operations/theo-doi.md#monitorcontrollerrunning) |
| Câu tốn thời gian | Những dạng câu tốn máy nhất, gộp theo khuôn | [`MonitorController.costlyQueries`](ma-nguon/operations/theo-doi.md#monitorcontrollercostlyqueries) |
| Sao lưu | Sao lưu ngay, đặt lịch, tải về, tải lên, khôi phục thành đồ thị mới hoặc thay đồ thị cũ | [`BackupService`](ma-nguon/operations/sao-luu.md#backupservicejava) |
| Nhật ký | Ai làm gì, lúc nào, được hay không; lọc theo người, việc, thời gian | [`AuditController`](ma-nguon/operations/nhat-ky.md#auditcontrollerjava) |
| Máy chủ | Khi chạy cụm: máy nào chính, máy nào tụt lại; thêm, bỏ, chuyển vai | [`ServerController`](ma-nguon/operations/theo-doi.md#servercontrollerjava) |

- **Mã.** Giao diện `pages/Operations`. Trang mã: [Nhật ký](ma-nguon/operations/nhat-ky.md), [Sao lưu](ma-nguon/operations/sao-luu.md), [Theo dõi](ma-nguon/operations/theo-doi.md).

### Tài khoản và quyền

| Thẻ | Làm được | Phía máy chủ |
|---|---|---|
| Tài khoản | Tạo từng người hoặc nhập từ CSV; khóa; đặt lại mật khẩu; trao quyền quản trị hệ thống | [`AccountService`](ma-nguon/auth/dich-vu.md#accountservicejava) |
| Thành viên | Thêm ai vào không gian nào, giao vai trò nào | [`MemberService`](ma-nguon/auth/dich-vu.md#memberservicejava) |
| Vai trò | Xem, ghi, xóa, chạy câu; trên đồ thị nào; chỉ vài loại đỉnh, loại cạnh; ẩn vài thuộc tính | [`RoleService`](ma-nguon/auth/dich-vu.md#roleservicejava) |
| Địa chỉ mạng | Chỉ cho một số mạng được vào | [`AddressService`](ma-nguon/auth/dich-vu.md#addressservicejava) |

- **Mã.** Giao diện `pages/Account`. Trang mã: [cả module auth](ma-nguon/auth.md). Kiến thức: [Bài 12](hoc/12-web-va-bao-mat.md).

### Mô hình AI

- **Làm được.** Chọn mô hình cho từng việc: trả lời, viết câu truy vấn, dựng đồ thị, tìm theo nghĩa; gọi thử; cho phép hay không cho phép gửi nội dung ra ngoài; sửa lời dặn; mở cửa cho trợ lý AI bên ngoài (MCP).
- **Dịch vụ dùng được.** Claude, các dịch vụ theo cách gọi của OpenAI, và Ollama chạy trên máy mình.
- **Mã.** Máy chủ [`AiSettingController`](ma-nguon/ai/cai-dat.md#aisettingcontrollerjava). Trang mã: [Cài đặt và kết nối mô hình](ma-nguon/ai/cai-dat.md).

## 5. Của riêng mỗi người

### Đăng nhập

Bằng tên và mật khẩu, hoặc bằng tài khoản công ty nếu người vận hành đã bật. Sai năm lần liền thì nghỉ một phút. Mã: [`LoginController`](ma-nguon/auth/api-va-bao-ve.md#logincontrollerjava), [`CompanyLogin`](ma-nguon/auth/luat-va-bang.md#companyloginjava).

### Hồ sơ của tôi

Đổi tên hiển thị, mật khẩu; chọn bao lâu không dùng thì tự thoát; tạo và thu hồi **API token** cho chương trình; nối với tài khoản công ty. Mã: `pages/My`, [`ProfileController`](ma-nguon/auth/api-va-bao-ve.md#profilecontrollerjava), [`TokenController`](ma-nguon/auth/api-va-bao-ve.md#tokencontrollerjava).

## 6. Dành cho chương trình khác

| Cửa | Để làm gì | Mã |
|---|---|---|
| API HTTP | Mọi việc làm được trên màn hình đều gọi được từ chương trình, bằng API token hoặc JWT | [Tra địa chỉ API](ma-nguon/tra-cuu.md#địa-chỉ-api) |
| `/api/docs` | Tài liệu API tự sinh, thử gọi được ngay | [Phần dùng chung của operations](ma-nguon/operations/dung-chung.md) |
| MCP | Trợ lý AI bên ngoài đọc được đồ thị, chỉ đọc | [Công cụ cho trợ lý AI](ma-nguon/ai/mcp.md) |
| Kafka | Nhận tin mỗi khi đồ thị thay đổi | [Gửi ra Kafka](ma-nguon/ingest/ra-ngoai.md) |
| `/actuator/prometheus` | Số liệu cho hệ thống theo dõi, chỉ quản trị hệ thống đọc được | [Bài 11](hoc/11-kiem-thu-van-hanh.md) |

## 7. Những việc chạy ngầm, không có màn hình

| Việc | Khi nào | Mã |
|---|---|---|
| Dựng chỉ mục cho dữ liệu cũ | Vừa thêm một chỉ mục | [`IndexBuildJob`](ma-nguon/graphdata/bao-tri.md#indexbuildjobjava) |
| Dọn đỉnh, cạnh của loại vừa xóa | Vừa xóa một loại | [`LabelCleanupJob`](ma-nguon/graphdata/bao-tri.md#labelcleanupjobjava) |
| Dọn mục hết hạn | Mỗi phút | [`ExpirationSweeper`](ma-nguon/graphdata/bao-tri.md#expirationsweeperjava) |
| Dọn kho của đồ thị đã xóa | Sau khi xóa, và sau khi khởi động | [`StoreCleaner`](ma-nguon/catalog/dich-vu.md#storecleanerjava) |
| Gửi thay đổi ra Kafka | Mỗi nửa giây, nếu bật | [`ChangeSender`](ma-nguon/ingest/ra-ngoai.md#changesenderjava) |
| Chạy việc nhập và sao lưu tới giờ hẹn | Theo lịch | [`ImportScheduler`](ma-nguon/ingest/viec-nhap.md#importschedulerjava), [`BackupPlans`](ma-nguon/operations/sao-luu.md#backupplansjava) |
