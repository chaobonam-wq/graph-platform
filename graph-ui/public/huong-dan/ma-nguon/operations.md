# operations: giữ cho máy chủ sống khỏe

Ứng dụng đã chạy, người dùng đã vào. Từ đây là việc của người trông máy chủ:

- Tối nay ổ đĩa hỏng thì dữ liệu có mất không? → **sao lưu**
- Sáng nay ai đã xóa đồ thị `ban_hang`? → **nhật ký**
- Sao hôm nay máy chậm thế? → **theo dõi**
- Chương trình khác gọi vào bằng địa chỉ nào? → **tài liệu API**

Module này đứng trên cùng, được phép gọi mọi module khác để gom số liệu. Không module nào gọi ngược lên nó.

## Bản đồ thư mục

```text
operations/
  package-info.java
  application/
    DisplayNames.java
    application/
      AuditLog.java
    domain/
      AuditEntry.java
      AuditFilter.java
    persistence/
      AuditCriteria.java
      AuditRepository.java
    web/
      AuditController.java
      AuditInterceptor.java
    application/
      BackupFiles.java
      BackupPlans.java
      BackupService.java
      BackupTasks.java
      GraphSnapshots.java
    domain/
      Backup.java
      BackupPlan.java
    persistence/
      BackupPlanRepository.java
      BackupRepository.java
    web/
      BackupController.java
    application/
      DatabaseHealth.java
      GraphActivityService.java
      GraphSizes.java
      MemoryGuard.java
      MetricsRecorder.java
      MonitorService.java
    web/
      MemoryInterceptor.java
      MonitorController.java
      ServerController.java
  web/
    ApiDocs.java
    ConfigController.java
    WebInterceptorConfig.java
```

| Thư mục | Câu hỏi nó trả lời |
|---|---|
| `audit` | Ai đã làm gì, lúc nào? Ghi ở [`AuditInterceptor`](operations/nhat-ky.md#auditinterceptorjava), đọc ở [`AuditLog`](operations/nhat-ky.md#auditlogjava) |
| `backup` | Sao lưu, khôi phục, đặt lịch, dọn bản cũ ra sao ([`BackupService`](operations/sao-luu.md#backupservicejava))? |
| `monitor` | Máy khỏe hay yếu ([`MonitorService`](operations/theo-doi.md#monitorservicejava))? Việc nào đang chạy, câu nào tốn nhất ([`GraphActivityService`](operations/theo-doi.md#graphactivityservicejava))? Bộ nhớ sắp hết thì từ chối ở đâu ([`MemoryInterceptor`](operations/theo-doi.md#memoryinterceptorjava))? |
| `web`, `application` | Phần cả ba việc trên cùng dùng: tài liệu API ([`ApiDocs`](operations/dung-chung.md#apidocsjava)), nơi khai báo các lớp chặn, tên hiển thị |

Ba việc này không dính tới nhau, nên chia theo **việc** trước. Trong `audit` và `backup` mới chia tiếp theo tầng: `web`, `application`, `domain`, `persistence`. Muốn sửa nhật ký thì chỉ cần mở thư mục `audit`.

## Sao lưu mà không phải dừng máy

Khó ở chỗ: đang chép dở thì có người ghi thêm, bản sao thành nửa cũ nửa mới. Cách giải dựa vào một tính chất của RocksDB: **file đã viết xong thì không bao giờ sửa**, chỉ thêm file mới.

```text
1. Giữ đồ thị một chốc                      (không ai sửa được cấu trúc)
2. Chép schema từ SQL ra
3. Tạo liên kết cứng tới các file của kho   (không chép byte nào nên rất nhanh)
4. Thả đồ thị ra                            ── từ đây mọi người ghi bình thường ──
5. Nén các file đó thành zip                (phần lâu nhất, chạy ở nền)
6. Đổi tên file và ghi một dòng vào SQL     (cùng lúc)
```

*Liên kết cứng* (*hard link*) là hai cái tên cùng trỏ tới một file trên đĩa. RocksDB bỏ file cũ đi thì tên thứ hai vẫn giữ được nội dung.

## Khôi phục mà không mất dữ liệu cũ khi hỏng giữa chừng

```text
1. Bung zip ra một chỗ tạm        hỏng ở đây: dữ liệu đang dùng chưa bị đụng tới
2. Mở thử kho mới
3. Trong một giao dịch: trỏ đồ thị sang kho mới, ghi schema mới
4. Giao dịch chốt rồi mới dọn kho cũ
```

Dữ liệu cũ còn nguyên cho tới khi dữ liệu mới chắc chắn dùng được.

## Nhật ký tự ghi

Người viết API không gọi hàm ghi nhật ký. Họ chỉ dán nhãn:

```java
@Audit("Xóa đồ thị")
@Allow.SpaceAdmin
@DeleteMapping("/{graph}")
void delete(...) { ... }
```

[`AuditInterceptor`](operations/nhat-ky.md#auditinterceptorjava) đứng quanh mọi yêu cầu, thấy nhãn thì ghi một dòng, kể cả khi việc đó bị từ chối. Kiểm thử `AllowTest` bắt mọi địa chỉ làm thay đổi dữ liệu phải có nhãn này, nên không ai quên được.

Nhật ký **không ghi nội dung dữ liệu**, chỉ ghi tên của thứ bị đụng tới.

## Bộ nhớ sắp hết thì làm gì

```text
Yêu cầu tới ─► phần bộ nhớ bị giữ sau lần dọn rác gần nhất ≤ 90%?  ─ đúng ─► cho vào
                         │ sai
                         ▼
                 dọn thật kỹ một lần (30 giây mới dọn một lần) ─► vẫn quá 90%? ─► từ chối, mã 429
```

Chỉ từ chối việc **mới**. Trang đăng nhập và trang giám sát luôn vào được, để quản trị viên còn dừng câu đang ngốn bộ nhớ. Xem [`MemoryGuard`](operations/theo-doi.md#memoryguardjava).

## Hai kiểu số liệu

| | Trang Giám sát trong ứng dụng | Prometheus |
|---|---|---|
| Nhớ bao lâu | Một giờ gần nhất, trong bộ nhớ | Tùy bạn cài |
| Lấy ở đâu | Mở là thấy | `/actuator/prometheus`, bằng token của quản trị hệ thống |
| Dùng khi | Xem nhanh lúc có chuyện | Theo dõi lâu dài, đặt báo động |

Kiểm tra máy còn sống: `/actuator/health`, không cần đăng nhập.

## Bảng trong cơ sở dữ liệu

| Bảng | Chứa gì |
|---|---|
| `audit_log` | Từng dòng nhật ký |
| `backup` | Mỗi bản sao lưu một dòng. File nằm trên đĩa |
| `backup_plan` | Lịch sao lưu của từng đồ thị |

## Cấu hình

| Khóa trong `application.properties` | Nghĩa |
|---|---|
| `graph.backup.directory` | Nơi cất file sao lưu. **Nên là ổ đĩa khác** với ổ chứa dữ liệu |
| `graph.backup.check-every` | Bao lâu ngó lịch một lần, mặc định 30 giây |
| `graph.audit.keep` | Giữ nhật ký bao lâu, mặc định 90 ngày |
| `graph.memory.limit` | Quá phần bộ nhớ này thì từ chối việc mới, mặc định 0,9 |
| `springdoc.…` | Địa chỉ của tài liệu API |

## Muốn sửa thì đụng vào đâu

| Muốn | Làm |
|---|---|
| Thêm một con số vào trang Giám sát | Thêm vào [`MetricsRecorder.Sample`](operations/theo-doi.md#metricsrecorderjava) và [`MetricsRecorder.record`](operations/theo-doi.md#metricsrecorderrecord), rồi vẽ ở giao diện |
| Ghi nhật ký cho một việc mới | Dán [`@Audit`](annotation.md#audit). Việc không đi qua controller thì phát sự kiện như [`ExternalSignIn`](auth/hop-dong.md#externalsigninjava) |
| Đổi cách xếp file trong bản sao lưu | Tăng `FORMAT` ở [`BackupFiles`](operations/sao-luu.md#backupfilesjava), và giữ được cách đọc bản cũ |
| Cất bản sao lưu lên kho đám mây | Thêm bước sau [`BackupFiles.keep`](operations/sao-luu.md#backupfileskeep); phần chụp và nén giữ nguyên |
| Thêm một module có địa chỉ API | Thêm vào [`ApiDocs.Area`](operations/dung-chung.md#apidocsjava), nếu không trang tài liệu báo lỗi |

## Chỗ còn yếu, biết để không ngạc nhiên

- Mỗi lần sao lưu là chép **toàn bộ**. Chưa có kiểu chỉ chép phần thay đổi.
- Tải về một bản sao lưu lớn qua mạng chậm có thể bị cắt, vì máy chủ web có giới hạn thời gian cho một câu trả lời gửi dần. Khi đó hãy chép thẳng file từ `graph.backup.directory`.
- Bản cũ do lịch tạo được nhận ra bằng **tên** đồ thị. Xóa đồ thị rồi tạo lại cùng tên, đặt lịch, thì các bản tự động của đồ thị cũ cũng bị tính vào số cần giữ và bị xóa dần.
- Ô chọn việc ở trang nhật ký chỉ kể những việc có nhãn. Việc của trợ lý AI và đăng nhập công ty vẫn được ghi, nhưng không chọn được trong ô đó.
- Tài liệu API ghi sai hình dạng phần thân của một số địa chỉ, vì nhiều controller cùng đặt tên record là `Form` và công cụ gộp chúng làm một.
- Các việc theo lịch chạy chung một luồng. Một việc chạy lâu thì việc khác phải đợi.

## Kiểm thử

| File | Kiểm gì |
|---|---|
| `operations/web/OperationsApiTest` | Sao lưu, nhật ký, giám sát, đi từ ngoài vào |
| `operations/backup/application/BackupTest` | Sao lưu lúc đang ghi, khôi phục, lịch, dọn bản cũ |
| `operations/backup/application/BackupFilesTest` | File zip trên đĩa |
| `operations/monitor/application/MemoryGuardTest` | Từ chối khi hết bộ nhớ |
| `operations/web/ApiDocsTest` | Tài liệu API sinh ra được |
| `RestartTest` | Tắt rồi mở lại, dữ liệu còn đủ |

## Mã nguồn từng dòng

- [Phần dùng chung và cấu hình web](operations/dung-chung.md): 5 file, thư mục `operations`, `operations/web`, `operations/application`.
- [Nhật ký](operations/nhat-ky.md): 7 file, thư mục `operations/audit/web`, `operations/audit/application`, `operations/audit/domain`, `operations/audit/persistence`.
- [Sao lưu và khôi phục](operations/sao-luu.md): 10 file, thư mục `operations/backup/web`, `operations/backup/application`, `operations/backup/domain`, `operations/backup/persistence`.
- [Theo dõi và bảo vệ bộ nhớ](operations/theo-doi.md): 9 file, thư mục `operations/monitor/web`, `operations/monitor/application`.
