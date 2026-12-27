# ingest: đưa dữ liệu vào, và báo thay đổi ra

Chưa có công ty nào bắt đầu bằng một đồ thị. Dữ liệu của họ nằm trong Excel, trong cơ sở dữ liệu kế toán, trong Kafka. Module này đưa chúng vào thành đỉnh và cạnh, và khi đồ thị thay đổi thì báo ngược lại cho hệ thống khác.

Ví dụ dùng suốt trang này: file `chuyen_tien.csv`.

```text
ma_gd,tu,den,so_tien,ngay
GD01,NG01,NG02,"500.000",31/01/2026
GD02,NG02,NG05,"1.200.000",01/02/2026
```

Ta muốn: ba đỉnh người, hai cạnh chuyển tiền.

## Bốn từ cần biết

| Từ | Nghĩa | Lớp |
|---|---|---|
| **Nguồn** | Dữ liệu nằm ở đâu, mở nó thế nào | [`Datasource`](ingest/nguon-khai-bao.md#datasourcejava) |
| **Ánh xạ** | Cột nào thành thuộc tính nào, dòng nào thành đỉnh, thành cạnh | [`Mapping`](ingest/nap.md#mappingjava) |
| **Việc nhập** | Nguồn + ánh xạ + lịch chạy. Khai một lần, dùng nhiều lần | [`ImportJob`](ingest/viec-nhap.md#importjobjava) |
| **Lần chạy** | Một lần làm theo việc nhập: đọc bao nhiêu dòng, hỏng mấy dòng | [`ImportRun`](ingest/viec-nhap.md#importrunjava) |

## Bản đồ thư mục

```text
ingest/
  package-info.java
  connector/
    AllowedHosts.java
    DatabaseReader.java
    DatabaseSource.java
    DatabaseTable.java
    FileSource.java
    GraphSource.java
    HdfsSource.java
    KafkaSource.java
    Source.java
    TableMetadataReader.java
    UploadStorage.java
    application/
      DatasourceService.java
      UploadService.java
    domain/
      Datasource.java
    persistence/
      DatasourceRepository.java
    web/
      DatasourceController.java
    application/
      ExportService.java
    web/
      ExportController.java
  format/
    CsvReader.java
    CsvWriter.java
    ExcelFile.java
    Format.java
    JsonReader.java
    RowReader.java
    SourceRow.java
    TextInput.java
    application/
      ImportRunner.java
      ImportRunService.java
      ImportScheduler.java
      ImportService.java
      LiveImports.java
    domain/
      ImportJob.java
      ImportRun.java
    persistence/
      ImportJobRepository.java
      ImportRunRepository.java
    web/
      ImportController.java
  load/
    ErrorFile.java
    ErrorFiles.java
    Importer.java
    Mapping.java
    RowWriter.java
    Splitter.java
    application/
      ChangeFeeds.java
    domain/
      ChangeEvents.java
    integration/
      ChangeSender.java
      PublishConfig.java
    web/
      ChangeController.java
    application/
      DatabaseImportService.java
      FileImportService.java
      GraphBuilder.java
    domain/
      ColumnProfile.java
      DatabasePlan.java
      FileProfile.java
      FileTables.java
      GraphNaming.java
      GraphPlanner.java
      PastImports.java
      PlanWriter.java
    web/
      DatabaseImportController.java
      FileImportController.java
      StartedImports.java
    application/
      SampleService.java
    web/
      SampleController.java
  web/
    CsvDownload.java
    SourceRowView.java
```

Module lớn nên chia theo **từng việc**, mỗi thư mục trả lời một câu hỏi:

| Thư mục | Câu hỏi |
|---|---|
| `datasource` | Ai được khai báo nguồn nào, mật khẩu cất ra sao? |
| `connector` | Nối tới file, SQL, Kafka, HDFS, đồ thị khác bằng cách nào? |
| `format` | Một file CSV, Excel, JSON được cắt thành từng dòng ra sao? |
| `load` | Từng dòng thành đỉnh và cạnh, ghi sao cho không mất, không trùng? |
| `job` | Khi nào chạy, ai cho chạy, chạy tới đâu rồi? |
| `relational` | Đưa mười bảng vào, máy chỉ ra cột nào khớp cột nào, người dùng chọn cái nào là quan hệ |
| `publish` | Đồ thị thay đổi thì báo cho ai? |
| `export`, `sample` | Xuất ra CSV; nạp dữ liệu mẫu |
| `web` | Hai dạng câu trả lời mà nhiều việc cùng dùng: một dòng của nguồn, và một file CSV tải về |

## Một dòng CSV đi đâu

```text
chuyen_tien.csv
   │  tải lên, cất thành file tên ngẫu nhiên            UploadStorage
   │  nhìn 64 KB đầu, nhận ra: UTF-8, ngăn bằng dấu phẩy   Format.guess
   ▼
CsvReader      "GD01,NG01,NG02,…"  →  SourceRow{ma_gd: GD01, tu: NG01, …}
   ▼
Importer       gom 1000 dòng một đợt
   ▼
Splitter       chia cho các luồng, dòng cùng nói về NG02 đi chung một luồng
   ▼
RowWriter      "500.000" → 500000,  "31/01/2026" → ngày,  rồi gọi editor.mergeVertex / mergeEdge
   ▼
graphdata      ghi vào RocksDB, chốt cùng lúc với "đã đọc tới dòng 1000"
```

Dòng nào sai (ví dụ ngày `32/01/2026`) thì không làm hỏng cả đợt. Nó được ghi vào file dòng hỏng kèm lý do. Người dùng tải file đó về, sửa, nhập lại.

## Ý quan trọng nhất: chạy lại lúc nào cũng đúng

Máy có thể sập ở bất kỳ dòng code nào. [`Importer`](ingest/nap.md#importerjava) giữ một lời hứa: **bật lại là làm tiếp, không thiếu và không trùng**. Bí quyết chỉ có một câu: *dữ liệu và chỗ đã đọc tới được ghi trong cùng một giao dịch*.

Từ đó sinh ra yêu cầu cho mọi loại nguồn: phải nói được "tôi đang đứng ở đâu" bằng một chuỗi, và mở lại được từ chuỗi đó.

| Nguồn | "Đang đứng ở đâu" là |
|---|---|
| File CSV, JSON | Số dòng đã qua |
| HDFS | Số dòng và tên file |
| Cơ sở dữ liệu | Giá trị khóa của dòng cuối |
| Kafka | Số tin kế tiếp của từng phân vùng |
| Đồ thị khác | ID của phần tử cuối |

Bảng SQL không có khóa thì không có câu trả lời. Khi đó nếu ánh xạ có cộng dồn, hệ thống từ chối chạy tiếp thay vì cho ra số sai.

## Vì sao đọc file hai lần

Cạnh chỉ nối được hai đỉnh đã có. Dòng 1 nói "An chuyển cho Bình", nhưng dòng khai báo Bình có thể ở tận dòng 900.000. Vì vậy lượt đầu ghi mọi đỉnh, lượt sau ghi mọi cạnh.

Riêng Kafka chảy mãi không quay lại được, nên ghi cả hai trong một lượt.

## Ba kiểu lịch

| Kiểu | Chạy khi nào | Chạy ở đâu | Bằng quyền của |
|---|---|---|---|
| `MANUAL` | Có người bấm | Hàng đợi tác vụ | Người bấm |
| `CRON` | Tới giờ hẹn, kiểm mỗi 30 giây | Hàng đợi tác vụ | Người lưu lịch |
| `LIVE` | Suốt ngày đêm, chỉ với Kafka | Một luồng riêng | Người lưu việc |

## Dựng đồ thị từ nhiều bảng

Kéo mười file CSV vào, hoặc trỏ tới một cơ sở dữ liệu. Máy đề xuất, người dùng quyết định:

```text
          DatabaseSource.describe          FileTables.inspect
          (đọc khóa đã khai báo)           (nhìn dữ liệu, ghi ra gợi ý)
                       └──────────┬──────────┘
                                  ▼
                           DatabaseTable        cùng một hình dạng
                                  ▼
                           GraphPlanner         theo khóa đã khai báo và lựa chọn lần trước
                                  ▼
                       người dùng xem và sửa     DatabasePlan
                                  ▼
                            PlanWriter          viết lệnh khai cấu trúc và ánh xạ
                                  ▼
                           GraphBuilder         làm thật, trong một giao dịch
```

Điểm đáng học: file CSV được **làm cho giống** một bảng SQL ngay từ đầu, nên ba bước phía dưới chỉ viết một lần.

Có ba loại căn cứ, và máy không được lẫn lộn chúng:

| Căn cứ | Ví dụ | Máy làm gì |
|---|---|---|
| Nguồn khai báo | Cột `phong` có khóa ngoại sang bảng `phong_ban` | Chọn sẵn thành quan hệ |
| Máy thấy trong dữ liệu | Mọi giá trị của `chu_so_huu` đều có trong `nguoi.ma_nguoi` | Chỉ gợi ý kèm số liệu, chờ người dùng chọn |
| Người dùng đã chọn lần trước | Lần trước đã nối `chu_so_huu` với `nguoi` | Đề xuất lại đúng như vậy, xem [`PastImports`](ingest/tu-bang.md#pastimportsjava) |

Tên quan hệ ban đầu là tên cột, giữ nguyên như trong nguồn. Máy không thêm chữ nào vào.

## Báo thay đổi ra Kafka

Bật ở phần cài đặt của đồ thị. Từ đó mỗi lần ghi, module [`graphdata`](graphdata.md) viết thêm một tin vào ngăn chờ, **cùng giao dịch**. [`ChangeSender`](ingest/ra-ngoai.md#changesenderjava) nửa giây một lần lấy tin trong ngăn gửi đi, Kafka nhận rồi mới xóa. Mẫu này tên là *Transactional Outbox*.

Bên nhận cần nhớ: một tin có thể tới hai lần, nhưng không bao giờ thiếu. Mỗi tin có số thứ tự để nhận ra tin trùng.

## An toàn

Nhập dữ liệu nghĩa là cho máy chủ đi ra ngoài theo lời người dùng, nên có nhiều lớp chặn:

| Nguy cơ | Cách chặn |
|---|---|
| Mượn máy chủ dò mạng nội bộ (SSRF) | [`AllowedHosts`](ingest/noi-nguon.md#allowedhostsjava), mặc định không cho nối đi đâu |
| Trỏ nguồn sang máy khác để lấy mật khẩu đang lưu | Đổi địa chỉ là phải nhập lại mật khẩu |
| Gửi tên file `../../…` | Mã file do máy chủ đặt, đúng mẫu mới nhận |
| File Excel nhỏ bung ra khổng lồ | Kiểm tổng kích thước sau khi bung |
| Câu SQL xóa dữ liệu của người ta | Kết nối chỉ đọc, chỉ nhận `SELECT` |
| Mật khẩu lọt vào JSON trả về | Mật khẩu ở cột riêng, API chỉ nói "có mật khẩu" |

## Cấu hình

| Khóa trong `application.properties` | Nghĩa |
|---|---|
| `graph.ingest.directory` | Nơi cất file tải lên và file dòng hỏng |
| `graph.ingest.upload-limit` | File lớn nhất được nhận, mặc định 2 GB |
| `graph.ingest.hosts` | Những máy được nối tới, đặt bằng biến `GRAPH_INGEST_HOSTS` |
| `graph.ingest.check-every` | Bao lâu ngó lịch một lần, mặc định 30 giây |
| `graph.ingest.retry-after` | Kafka hỏng thì chờ bao lâu rồi thử lại, mặc định 60 giây |
| `graph.changes.topic-prefix` | Chữ đứng đầu tên topic gửi ra |

## Muốn sửa thì đụng vào đâu

| Muốn | Làm |
|---|---|
| Thêm một loại nguồn, ví dụ Google Sheets | Viết lớp cài [`Source`](ingest/noi-nguon.md#sourcejava) và một lớp đọc cài [`RowReader`](ingest/dinh-dang.md#rowreaderjava). Thêm giá trị vào [`Source.Type`](ingest/noi-nguon.md#sourcejava). Giao diện thêm ô nhập |
| Nhận thêm một định dạng, ví dụ XML | Thêm vào [`Format.Kind`](ingest/dinh-dang.md#formatjava), viết lớp đọc cài [`RowReader`](ingest/dinh-dang.md#rowreaderjava), nối ở [`Format.read`](ingest/dinh-dang.md#formatread) |
| Nhận thêm cách viết đúng/sai, kiểu số, kiểu ngày | [`RowWriter.convert`](ingest/nap.md#rowwriterconvert) |
| Đổi cách đề xuất bảng nào là đỉnh, bảng nào là cạnh | [`GraphPlanner`](ingest/tu-bang.md#graphplannerjava), rồi thêm ví dụ vào `GraphPlannerTest` |

## Chỗ còn yếu, biết để không ngạc nhiên

- Nối tới cơ sở dữ liệu có giới hạn thời gian **khi nối**, chưa có giới hạn khi đang đọc. Máy kia treo giữa chừng thì việc nhập treo theo.
- [`GraphBuilder`](ingest/tu-bang.md#graphbuilderjava) nhận ra việc nhập cũ bằng **tên hiển thị**. Hai bảng có tên rất dài, giống nhau ở phần đầu, bị cắt thành một tên thì đụng nhau.
- HDFS chưa hỗ trợ Kerberos.
- MySQL, SQL Server, Oracle và HDFS thật chưa được chạy thử. Các bài kiểm thử dùng H2, PostgreSQL và một máy chủ WebHDFS giả.

## Kiểm thử

| File | Kiểm gì |
|---|---|
| `ingest/job/application/ImporterTest` | Nhập, dừng giữa chừng, chạy tiếp, dòng hỏng |
| `ingest/job/application/IngestApiTest` | Cả đường qua địa chỉ web, có quyền |
| `ingest/job/application/LiveImportsTest` | Đọc Kafka |
| `ingest/load/SplitterTest` | Dòng đụng nhau luôn ở cùng phần |
| `ingest/format/…` | CSV, Excel, đoán bảng mã |
| `ingest/relational/…` | Tìm khóa, gợi ý mối nối, đề xuất, dựng thật |
| `ingest/publish/PublishTest` | Gửi thay đổi ra Kafka |
| `ingest/connector/…` | Từng loại nguồn |

## Mã nguồn từng dòng

- [Khai báo nguồn dữ liệu](ingest/nguon-khai-bao.md): 8 file, thư mục `ingest`, `ingest/web`, `ingest/datasource/web`, `ingest/datasource/application`, `ingest/datasource/domain`, `ingest/datasource/persistence`.
- [Nối tới từng loại nguồn](ingest/noi-nguon.md): 11 file, thư mục `ingest/connector`.
- [Đọc CSV, Excel, JSON](ingest/dinh-dang.md): 8 file, thư mục `ingest/format`.
- [Nạp vào đồ thị](ingest/nap.md): 6 file, thư mục `ingest/load`.
- [Việc nhập và lịch chạy](ingest/viec-nhap.md): 10 file, thư mục `ingest/job/web`, `ingest/job/application`, `ingest/job/domain`, `ingest/job/persistence`.
- [Dựng đồ thị từ bảng](ingest/tu-bang.md): 14 file, thư mục `ingest/relational/web`, `ingest/relational/application`, `ingest/relational/domain`.
- [Gửi ra Kafka, xuất và dữ liệu mẫu](ingest/ra-ngoai.md): 9 file, thư mục `ingest/publish/web`, `ingest/publish/application`, `ingest/publish/domain`, `ingest/publish/integration`, `ingest/export/web`, `ingest/export/application`, `ingest/sample/web`, `ingest/sample/application`.
