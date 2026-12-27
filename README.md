# Nền tảng đồ thị

Lưu, xem, sửa dữ liệu dạng đồ thị, nhập từ file Excel, cơ sở dữ liệu và Kafka, dựng đồ thị từ văn bản, truy vấn bằng Gremlin, Cypher hoặc hỏi bằng lời, chạy 59 thuật toán đồ thị, tìm những người hoặc vật giống nhau, phân quyền và sao lưu, tất cả qua giao diện web tiếng Việt. Máy chủ tự viết bằng Java và Spring Boot, đỉnh và cạnh lưu trên RocksDB. Giao diện sửa từ Hubble của Apache HugeGraph.

| Thư mục, tài liệu | Có gì |
|---|---|
| [Bản đồ mã nguồn](docs/README.md) | Tìm theo tính năng, từ trang React đến lớp Java và bài thử |
| `graph-server` | Máy chủ: Spring Boot, một dự án Maven |
| `graph-ui` | Giao diện React; `build/` là bản đã đóng gói |
| [KE-HOACH.md](docs/KE-HOACH.md) | Sáu pha, đang ở đâu |
| [THIET-KE.md](docs/THIET-KE.md) | Kiến trúc, các miền và ranh giới |
| [DAC-TA.md](docs/DAC-TA.md) | Từng miền: dữ liệu, luật, API |
| [COT-LOI.md](docs/COT-LOI.md) | Lõi lưu trữ, và nên đọc mã theo thứ tự nào |
| [Học lập trình qua dự án](graph-ui/public/huong-dan/hoc/00-mo-dau.md) | 12 trang dạy Java, Spring, cơ sở dữ liệu, thuật toán, hệ phân tán và AI bằng chính mã ở đây |
| [Mã nguồn: từng file, từng dòng](graph-ui/public/huong-dan/ma-nguon/ban-do.md) | Mọi file, hàm, annotation của máy chủ, kèm [sổ tay bảo trì](graph-ui/public/huong-dan/ma-nguon/bao-tri.md) và bảng tra địa chỉ API |
| [CHANGELOG.md](CHANGELOG.md), [CONTRIBUTING.md](CONTRIBUTING.md), [SECURITY.md](SECURITY.md) | Đã thay đổi gì, cách góp mã, cách báo lỗ hổng |

**Mới vào thì đọc trong ứng dụng cho dễ:** mở giao diện rồi bấm dấu **?** ở góc trên bên phải. Ở đó có hướng dẫn sử dụng kèm hình, và ba tài liệu viết cho người mới: *Kiến trúc tổng thể*, *Kiến trúc source code*, *Công nghệ sử dụng*. Bản gốc nằm ở [graph-ui/public/huong-dan](graph-ui/public/huong-dan).

## Chạy

Cần **JDK 25** và Maven 3.9 trở lên. Không cần cài cơ sở dữ liệu, không cần Node.

```powershell
$env:JAVA_HOME = "C:\đường\dẫn\tới\jdk-25"
$env:GRAPH_ADMIN_PASSWORD = "mật khẩu bạn chọn"   # chỉ có tác dụng ở lần chạy đầu
cd graph-server
mvn spring-boot:run
```

Mở <http://127.0.0.1:8080>, đăng nhập bằng `admin`. Cổng 8080 đang có chương trình khác dùng thì đặt thêm `$env:GRAPH_PORT = "8090"`. Nếu không đặt `GRAPH_ADMIN_PASSWORD` thì mật khẩu được sinh ngẫu nhiên và in ra màn hình đúng một lần, ở lần chạy đầu.

Trên Windows, bấm đúp `chay.cmd` để mở máy chủ ở cổng 8090. Khi máy chủ sẵn sàng, chương trình mở trình duyệt.
`chay.cmd --kiem-tra` chỉ kiểm tra và đóng gói máy chủ nếu cần. Lệnh so sánh nội dung JAR và đầu vào gồm
`src/main`, `pom.xml` cùng cấu hình kiểm tra mã. Nếu có thay đổi hoặc thiếu dấu kiểm tra, Maven đóng gói
trong thư mục tạm. Nếu đóng gói lỗi, chương trình dừng và giữ lại JAR trước đó. Để chạy bản tùy chỉnh
như `-Pdrivers`, dùng trực tiếp `java -jar` sau khi đóng gói. Lệnh này không dựng lại phần giao diện.

Có thể đặt riêng `GRAPH_JAVA_HOME` để giữ nguyên JDK của dự án khác. Nếu chưa đặt và `JAVA_HOME`
thiếu hoặc cũ, chương trình thử tìm JDK 25 trong `%LOCALAPPDATA%\Data360Lab\Services\jdk25`.

```powershell
setx GRAPH_JAVA_HOME "C:\đường\dẫn\tới\jdk-25"   # rồi mở cửa sổ mới
```

Báo lỗi `release version 25 not supported` nghĩa là Maven đang dùng JDK cũ hơn: xem lại `JAVA_HOME`.

Lần đầu nên thử: **Danh sách đồ thị → Tạo đồ thị**, chọn luôn một bộ dữ liệu mẫu trong hộp đó, rồi bấm **Xem dữ liệu**. Muốn viết câu truy vấn thì bấm **Truy vấn đồ thị này**; nút **Ngôn ngữ** ở đầu trang để đổi giữa Gremlin và Cypher:

```
g.V().limit(10)
MATCH (n)-[r]->(m) RETURN n, r, m LIMIT 10
```

Thuật toán nằm ở **Phân tích nâng cao → Thuật toán đồ thị**: chọn thuật toán, điền tham số, bấm chạy là thấy bảng kết quả và hình.

Muốn tìm người giống một người: mở người đó ở **Xem dữ liệu → Tìm dữ liệu** rồi bấm **Tìm người giống**. Máy so theo quan hệ, hoạt động và đặc điểm, và nói rõ giống ở chỗ nào.

Câu Cypher nặng tự chạy trên nhiều nhân của máy. Muốn đổi số nhân thì đặt `graph.query.parallel`, xem [DAC-TA.md](docs/DAC-TA.md), mục cấu hình.

## Nhập dữ liệu

Mở đồ thị, bấm **Thêm dữ liệu** rồi chọn theo thứ bạn đang có:

| Bạn có | Chọn |
|---|---|
| Một bảng Excel, CSV hoặc JSON | Nhập nhanh từ file |
| Nhiều file, hoặc một file Excel nhiều trang | Nhập cả bộ file |
| Một cơ sở dữ liệu quan hệ | Dựng từ cơ sở dữ liệu |
| Văn bản | Dựng đồ thị từ văn bản, cần bật AI |
| Kafka, HDFS, hoặc muốn tự ghép từng cột | Tự khai báo việc nhập |

Máy chỉ ra cột nào khớp với bảng nào kèm số liệu, bạn chọn cột nào là quan hệ rồi mới bấm dựng. Để thử, thả file [con-nguoi-360.xlsx](graph-ui/public/huong-dan/file-mau/con-nguoi-360.xlsx) vào *Nhập cả bộ file*. File có 17 trang tính và 36.509 dòng dữ liệu giả lập.

Dòng nào hỏng thì nằm trong một file riêng kèm lý do: tải về, sửa rồi nhập lại chỉ những dòng đó.

MySQL và Oracle cần trình điều khiển của hãng, không đi kèm vì giấy phép: đóng gói bằng `mvn package -Pdrivers`.

Muốn đọc từ cơ sở dữ liệu, Kafka hay HDFS thì phải cho phép địa chỉ của chúng trước khi mở máy chủ:

```powershell
$env:GRAPH_INGEST_HOSTS = "10.0.0.5:5432, 10.0.0.6:9092"
```

## Gửi thay đổi ra Kafka

Hệ thống khác cần biết ngay khi đồ thị đổi thì cho đồ thị gửi tin ra Kafka. Khai báo Kafka trước khi mở máy chủ:

```powershell
$env:GRAPH_KAFKA_SERVERS = "10.0.0.6:9092"
```

Rồi vào danh sách đồ thị, mở menu của đồ thị đó, chọn **Gửi thay đổi ra Kafka**. Mẫu tin và những điều bên nhận cần biết nằm ở mục 3.8 của [DAC-TA.md](docs/DAC-TA.md).

Kafka cần đăng nhập thì đặt thêm các biến của Spring Boot:

```powershell
$env:SPRING_KAFKA_SECURITY_PROTOCOL = "SASL_SSL"
$env:SPRING_KAFKA_PROPERTIES_SASL_MECHANISM = "PLAIN"
$env:SPRING_KAFKA_PROPERTIES_SASL_JAAS_CONFIG = 'org.apache.kafka.common.security.plain.PlainLoginModule required username="..." password="...";'
```

## Dùng AI

Mặc định AI tắt, không có gì được gửi ra ngoài. Tài khoản `admin` bật ở **Quản trị → Mô hình AI**:

1. Ở ô **Trả lời câu hỏi**, bấm **Chọn mô hình**, chọn dịch vụ rồi điền tên mô hình và khóa. Địa chỉ thì để trống, trừ khi dùng dịch vụ khác:

   | Dịch vụ | Khóa |
   |---|---|
   | Claude | tạo ở [platform.claude.com](https://platform.claude.com) |
   | Theo cách gọi của OpenAI: OpenAI, vLLM, LM Studio, DeepSeek… | của dịch vụ đó |
   | Ollama, chạy ngay trên máy mình | không cần |

2. Bấm **Gọi thử** để biết đã nối được chưa.
3. Muốn hỏi đáp và dựng đồ thị thì bật thêm *Cho gửi nội dung đồ thị và tài liệu tới dịch vụ này*. Không bật thì AI chỉ viết được câu truy vấn, vì việc đó chỉ cần schema.
4. Muốn tìm tài liệu theo nghĩa thì chọn thêm mô hình ở ô **Tìm theo nghĩa**. Không chọn thì vẫn tìm theo từ.

Với Ollama, đặt `OLLAMA_CONTEXT_LENGTH` từ 8192 trở lên trước khi mở nó. Để ngắn quá thì phần đầu của lời dặn bị cắt mà không báo gì.

Nếu máy có thư mục `ai-local` bên cạnh `graph-platform`, bấm đúp `ai-local/chay-ai.cmd` để chạy Ollama với hai mô hình đã thử. Bộ cài cục bộ này nặng khoảng 6 GB và không đi kèm kho Git. Trên máy thử không có card đồ họa, mỗi câu trả lời mất 40 đến 50 giây. Xem tốc độ và độ đúng ở [THIET-KE.md](docs/THIET-KE.md), mục 5.

Trợ lý bên ngoài như Claude Code nối vào được qua MCP, sau khi bật *Cho trợ lý AI nối vào* ở cùng trang đó:

```
claude mcp add --transport http graph-platform http://127.0.0.1:8080/api/v1.3/mcp --header "Authorization: Bearer gp_..."
```

Trợ lý có đúng quyền của người tạo token và chỉ đọc được. Muốn thêm dữ liệu thì nó gửi đề xuất, chờ người duyệt.

## Cho người khác dùng

Ở **Quản trị → Tài khoản và quyền**: tạo tài khoản, rồi sang thẻ **Thành viên** thêm người đó vào không gian với một vai trò. Hai vai trò có sẵn là *Người xem* và *Người sửa*; muốn hẹp hơn, ví dụ chỉ xem một đồ thị, chỉ một số loại đỉnh, hoặc không thấy vài thuộc tính, thì tạo vai trò riêng.

Máy chủ mặc định chỉ nghe ở `127.0.0.1`. Muốn máy khác vào được thì đặt `GRAPH_ADDRESS`, và nên đặt sau HTTPS.

Chương trình khác gọi API bằng token, tạo ở **Hồ sơ của tôi**. Danh sách API ở `/api/docs`, đăng nhập rồi mới xem được:

```
curl -H "Authorization: Bearer gp_..." http://127.0.0.1:8080/api/v1.3/graphspaces/DEFAULT/graphs
```

### Đăng nhập bằng tài khoản công ty

Dùng được với mọi máy chủ danh tính theo chuẩn OpenID Connect: Keycloak, Microsoft Entra ID, Google Workspace, Okta… Ở phía bên đó tạo một ứng dụng web (confidential client) với địa chỉ quay về là:

```
https://do-thi.cong-ty.vn/api/v1.3/auth/oidc/callback/company
```

rồi đặt cho máy chủ này:

```powershell
$env:GRAPH_OIDC = "true"
$env:GRAPH_OIDC_ISSUER = "https://sso.cong-ty.vn/realms/cong-ty"
$env:GRAPH_OIDC_CLIENT_ID = "graph-platform"
$env:GRAPH_OIDC_CLIENT_SECRET = "..."
$env:GRAPH_PUBLIC_URL = "https://do-thi.cong-ty.vn"
```

| Dịch vụ | `GRAPH_OIDC_ISSUER` |
|---|---|
| Keycloak | `https://máy-chủ/realms/tên-realm` |
| Microsoft Entra ID | `https://login.microsoftonline.com/mã-tenant/v2.0` |
| Google | `https://accounts.google.com` |

Trang đăng nhập sẽ có thêm nút **Đăng nhập bằng tài khoản công ty**. Ai đã có tài khoản ở đây thì đăng nhập bằng mật khẩu một lần, vào **Hồ sơ của tôi → Nối tài khoản**. Muốn người mới tự có tài khoản ở lần vào đầu tiên thì đặt `graph.oidc.create-accounts=true`; tài khoản đó chưa có quyền gì cho tới khi được thêm vào một không gian.

Chương trình khác cũng gọi được API bằng JWT do máy chủ danh tính cấp cho ứng dụng này, gửi trong `Authorization: Bearer` như API token.

Phần này đã thử với một máy chủ danh tính giả lập, chưa thử với Keycloak, Entra ID hay Google thật.

## Dữ liệu và sao lưu

Trong `graph-server/data`: `graph-server.mv.db` giữ tài khoản, schema và tác vụ; `graphs/` giữ đỉnh và cạnh; `backups/` giữ các bản sao lưu; `ingest/` giữ file tải lên và các dòng hỏng; `search/` là chỉ mục tìm trong tài liệu; `secret.key` là khóa mã hóa mật khẩu của các nguồn dữ liệu và khóa AI. Xóa cả thư mục là quay về như mới.

Sao lưu từng đồ thị ở **Quản trị → Vận hành → Sao lưu**, làm ngay hoặc đặt lịch; đồ thị vẫn đọc ghi bình thường trong lúc đó. Tài khoản, quyền, tài liệu và đề xuất của AI không nằm trong các bản này. Muốn giữ cả những thứ đó thì tắt máy chủ rồi chép nguyên thư mục `data`, hoặc sao lưu PostgreSQL bằng công cụ của nó.

Prometheus lấy số liệu ở `/actuator/prometheus`, gửi kèm token của quản trị hệ thống.

Chạy thật thì dùng PostgreSQL thay cho file H2:

```powershell
$env:GRAPH_DB_URL = "jdbc:postgresql://127.0.0.1:5432/graph"
$env:GRAPH_DB_USERNAME = "graph"
$env:GRAPH_DB_PASSWORD = "..."
```

### Chạy nhiều máy chủ

Một máy hỏng thì máy khác thay sau vài giây. Cần ít nhất ba máy, một PostgreSQL và một Redis dùng chung, và một ổ dùng chung cho thư mục sao lưu và nhập dữ liệu. Đặt trên cả ba máy, chỉ khác nhau ở `GRAPH_CLUSTER_ID`:

```powershell
$env:SPRING_PROFILES_ACTIVE = "cluster"
$env:GRAPH_CLUSTER_ID = "a"            # máy kia là b, c
$env:GRAPH_CLUSTER_SERVERS = "a=10.0.0.1:8080:9080, b=10.0.0.2:8080:9080, c=10.0.0.3:8080:9080"
$env:GRAPH_CLUSTER_SECRET = "..."      # tự nghĩ ra, từ 16 ký tự
$env:GRAPH_SECRET_KEY = "..."          # 32 byte ngẫu nhiên viết kiểu base64
$env:GRAPH_DB_URL = "jdbc:postgresql://10.0.0.9:5432/graph"
$env:GRAPH_DB_USERNAME = "graph"
$env:GRAPH_DB_PASSWORD = "..."
$env:GRAPH_REDIS_HOST = "10.0.0.9"
$env:GRAPH_ADDRESS = "0.0.0.0"
java -jar graph-server-0.1.0-SNAPSHOT.jar --graph.backup.directory=/o-chung/backups --graph.ingest.directory=/o-chung/ingest
```

Cổng 9080 và cổng 8080 phải mở giữa các máy, nhưng cổng 9080 không được mở ra ngoài. Người dùng gọi máy nào cũng được; đặt bộ cân bằng tải phía trước thì cho nó hỏi `/actuator/health/readiness`.

Xem các máy, đổi máy chính, thêm và bỏ máy ở **Quản trị → Vận hành → Máy chủ**. Máy thêm vào sau dùng cấu hình y như trên, riêng `GRAPH_CLUSTER_ID` viết đủ: `d=10.0.0.4:8080:9080`.

Đang chạy một máy mà muốn chuyển thành cụm thì chuyển SQL sang PostgreSQL trước, chép thư mục `data/graphs` cho **cả ba máy** lúc máy chủ đang tắt, rồi mới bật cụm. Cần biết các giới hạn thì xem mục 3.10 của [DAC-TA.md](docs/DAC-TA.md).

Nên tạo cơ sở dữ liệu PostgreSQL với bảng mã và locale UTF-8. Locale `C` chỉ biết đổi chữ hoa chữ thường của tiếng Anh, nên tìm "đạt" sẽ không ra "Đạt".

Bộ kiểm thử của máy chủ đã chạy đủ trên cả H2 lẫn PostgreSQL 19.

Các cấu hình khác ở mục 4 của [DAC-TA.md](docs/DAC-TA.md).

## Kiểm thử và đóng gói

```powershell
cd graph-server
mvn test      # chỉ kiểm thử
mvn verify    # kiểm thử, soát mã, đo độ phủ
mvn spotless:apply   # tự trình bày lại mã theo kiểu chung
mvn package
java -jar target/graph-server-0.1.0-SNAPSHOT.jar
```

Đo tốc độ thì mở `SpeedCheck` trong thư mục kiểm thử và chạy hàm `main`, mất khoảng 2 phút. Kết quả gần nhất ở [THIET-KE.md](docs/THIET-KE.md), mục 5.

Có sẵn `Dockerfile`, `compose.yaml` và cấu hình GitHub Actions, nhưng **chưa chạy thử** lần nào vì máy phát triển không có Docker.

Sửa giao diện thì xem [graph-ui/README.md](graph-ui/README.md).
