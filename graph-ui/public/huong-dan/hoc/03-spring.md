# Spring Framework và Spring Boot

Trang này đi theo **một yêu cầu duy nhất** từ lúc rời trình duyệt tới lúc dữ liệu nằm trong cơ sở dữ liệu: bạn bấm **Tạo đồ thị**, gõ `hoc_tap`, bấm lưu. Mỗi trạm dừng dạy một phần của Spring.

```text
POST /api/v1.3/graphspaces/DEFAULT/graphs/hoc_tap     {"nickname": "Học tập"}

 trình duyệt
   │
   ▼  (mục 6) Lớp canh cửa: đã đăng nhập chưa?          SecurityConfig
   ▼  (mục 4) Địa chỉ này thuộc phương thức nào?         GraphController.create
   ▼  (mục 6) Người này có được làm việc này không?      @Allow.SpaceAdmin
   ▼  (mục 7) Mở giao dịch SQL                           @Transactional
   ▼          Luật nghiệp vụ                              GraphService.create
   ▼  (mục 8) Câu lệnh SQL                               GraphRepository
   ▼  (mục 9) Báo cho các miền khác biết                 GraphCreated
   ▼  (mục 5) Đổi kết quả thành JSON, hoặc lỗi thành câu báo lỗi
 trình duyệt
```

Trước đó cần trả lời câu hỏi nền tảng: **ai tạo ra các đối tượng này và nối chúng lại với nhau?**

## 1. IoC và DI: Spring tạo đối tượng hộ bạn

**Nói đơn giản.** Bạn vào quán ăn, gọi món và ngồi chờ. Bạn không vào bếp, không biết ai nấu. Nếu tự nấu, bạn phải đi chợ, có bếp, có nồi. Trong lập trình, "tự nấu" là tự `new` mọi thứ mình cần:

```java
var kho = new GraphStores(...);
var quyen = new PermissionService(...);
var dichVu = new GraphService(kho, quyen, ...);
var dieuKhien = new GraphController(dichVu, ...);
```

Dự án có vài trăm lớp như vậy, viết tay thì rất dài và sai thứ tự là hỏng. Spring đọc xem lớp nào cần gì rồi tự tạo theo đúng thứ tự.

- **IoC** (đảo ngược quyền điều khiển): việc tạo đối tượng chuyển từ bạn sang Spring.
- **DI** (tiêm phụ thuộc): Spring đưa thứ bạn cần vào hàm khởi tạo.
- **Bean**: đối tượng do Spring tạo và giữ. Mặc định mỗi loại **một cái** cho cả ứng dụng.

Lớp chỉ cần khai "tôi cần những thứ này" ở hàm khởi tạo:

```java
// catalog/web/GraphController.java
GraphController(
        GraphService graphs, SpaceService spaces, PermissionService permissions, List<GraphDetail> details) {
    this.graphs = graphs;
    this.spaces = spaces;
    this.permissions = permissions;
    this.details = details;
}
```

Không có chữ `new` nào, cũng không cần `@Autowired`: lớp có một hàm khởi tạo duy nhất thì Spring tự dùng nó.

**Vì sao dự án không dùng `@Autowired` lên trường?** Vì với hàm khởi tạo thì trường để `final` được, đối tượng tạo xong là đủ đồ, và lúc kiểm thử bạn tự `new` được mà không cần Spring. Ngoài ra, khi hàm khởi tạo có quá nhiều tham số, bạn nhìn thấy ngay là lớp đang ôm quá nhiều việc.

**Làm một Spring tí hon để hết bí ẩn.** Chương trình sau có đủ: tự tìm thứ cần, tự tạo theo thứ tự, và gom mọi lớp cùng hợp đồng vào một `List`:

```java
// Tự gõ: SpringTiHon.java
import java.lang.reflect.Constructor;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SpringTiHon {
    interface ChiTiet {
        String them(String doThi);
    }

    static class SoDinh implements ChiTiet {
        public String them(String doThi) {
            return "4 đỉnh";
        }
    }

    static class HinhVe implements ChiTiet {
        public String them(String doThi) {
            return "hình vẽ nhỏ";
        }
    }

    static class DieuKhien {
        final List<ChiTiet> chiTiet;

        DieuKhien(List<ChiTiet> chiTiet) {
            this.chiTiet = chiTiet;
        }
    }

    static final List<Class<?>> KHAI_BAO = List.of(DieuKhien.class, SoDinh.class, HinhVe.class);
    static final Map<Class<?>, Object> DA_TAO = new LinkedHashMap<>();

    static Object lay(Class<?> loai) throws Exception {
        if (DA_TAO.containsKey(loai)) return DA_TAO.get(loai);
        Constructor<?> ham = loai.getDeclaredConstructors()[0];
        List<Object> can = new ArrayList<>();
        for (Type kieu : ham.getGenericParameterTypes()) {
            if (kieu instanceof ParameterizedType danhSach) {
                Class<?> hopDong = (Class<?>) danhSach.getActualTypeArguments()[0];
                List<Object> tatCa = new ArrayList<>();
                for (Class<?> mot : KHAI_BAO) if (hopDong.isAssignableFrom(mot)) tatCa.add(lay(mot));
                can.add(tatCa);
            } else {
                can.add(lay((Class<?>) kieu));
            }
        }
        Object moi = ham.newInstance(can.toArray());
        System.out.println("tạo " + loai.getSimpleName());
        DA_TAO.put(loai, moi);
        return moi;
    }

    public static void main(String[] args) throws Exception {
        DieuKhien dieuKhien = (DieuKhien) lay(DieuKhien.class);
        for (ChiTiet mot : dieuKhien.chiTiet) System.out.println("hoc_tap: " + mot.them("hoc_tap"));
    }
}
```

```text
tạo SoDinh
tạo HinhVe
tạo DieuKhien
hoc_tap: 4 đỉnh
hoc_tap: hình vẽ nhỏ
```

Đúng ý tưởng của `List<GraphDetail>` trong `GraphController`: thêm một lớp thực hiện hợp đồng thì danh sách tự dài ra.

> **Hay nhầm.** Bean là đồ dùng chung cho mọi yêu cầu cùng lúc. Đừng cất thông tin của một người dùng vào trường của `@Service`, người khác sẽ đọc thấy.

## 2. Spring tìm thấy các lớp bằng cách nào?

Điểm khởi đầu chỉ có vài dòng:

```java
// GraphPlatformApplication.java
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class GraphPlatformApplication {
    public static void main(String[] args) {
        SpringApplication.run(GraphPlatformApplication.class, args);
    }
}
```

`@SpringBootApplication` gồm ba việc: quét mọi lớp trong thư mục này trở xuống, tự cấu hình theo thư viện có mặt, và cho phép khai bean ngay tại đây. Lớp nào có nhãn sau thì thành bean:

| Nhãn | Ý nghĩa | Ví dụ |
|---|---|---|
| `@Component` | Bean nói chung | `GraphStatistics`, `TaskRunner` |
| `@Service` | Nơi có luật nghiệp vụ | `GraphService`, `TaskService` |
| `@RestController` | Nhận HTTP, trả JSON | `GraphController` |
| `@Configuration` với `@Bean` | Tự viết cách tạo, thường cho lớp của thư viện | `WebConfig`, `SecurityConfig` |

Interface kế thừa `ListCrudRepository` cũng thành bean, dù bạn không viết lớp nào (mục 8).

**Bật tắt cả một nhóm.** Đăng nhập bằng tài khoản công ty chỉ cần khi có khai báo. Lớp này chỉ tồn tại khi cấu hình bật:

```java
// auth/integration/CompanyLogin.java
@Component
@ConditionalOnBooleanProperty("graph.oidc.enabled")
public class CompanyLogin implements ExternalLogin {
```

Nơi cần nó dùng `ObjectProvider<ExternalLogin>`, nghĩa là "có thì đưa, không có thì thôi".

## 3. Spring Boot thêm gì vào Spring Framework?

**Nói đơn giản.** Spring Framework là bộ linh kiện. Spring Boot là chiếc xe đã lắp sẵn, vặn chìa là chạy.

1. **Starter.** Khai một dòng, có đủ thư viện hợp phiên bản với nhau. `spring-boot-starter-webmvc` kéo theo máy chủ web, JSON và Spring MVC.
2. **Tự cấu hình.** Thấy có H2 hoặc PostgreSQL và có địa chỉ kết nối thì tự tạo bể kết nối. Bạn tự khai bean thì phần tự động nhường.
3. **Đóng gói.** Ra một file `.jar` chạy được ngay, không cần cài máy chủ web riêng.

**Cấu hình từ bên ngoài.** Con số nào người vận hành có thể muốn đổi thì nằm ở `application.properties`, không nằm trong mã:

```properties
# application.properties
server.port=${GRAPH_PORT:8080}
# …
graph.query.direct.time=30s
graph.query.direct.reads=800000
graph.query.direct.results=1000
```

`${GRAPH_PORT:8080}` đọc là: lấy biến môi trường `GRAPH_PORT`, không có thì dùng 8080.

Đọc vào mã bằng một record, mỗi dấu chấm thành một tầng:

```java
// execution/runtime/QueryLimits.java
@ConfigurationProperties("graph.query")
public record QueryLimits(int workers, int parallel, Limit direct, Limit task) {
    /** Một câu được chạy lâu nhất bao nhiêu, đọc nhiều nhất và trả về nhiều nhất bao nhiêu dòng. */
    public record Limit(Duration time, long reads, int results) {}
}

```

Spring đổi `30s` thành `Duration` và `800000` thành `long`. Gõ sai kiểu thì ứng dụng **không khởi động được** và chỉ rõ dòng sai, tốt hơn nhiều so với chạy rồi mới hỏng.

**Profile: nhiều bộ cấu hình.** Đặt `SPRING_PROFILES_ACTIVE=cluster` thì `application-cluster.properties` được đọc thêm, đè lên bản gốc: phiên đăng nhập chuyển sang Redis, dữ liệu dùng chung PostgreSQL. Lúc kiểm thử thì dùng profile `test`, chạy trên H2 trong bộ nhớ.

> **Tự làm.** Mở máy chủ với biến môi trường `GRAPH_PORT=8095`. Bạn vừa đổi hành vi của chương trình mà không sửa dòng mã nào.

## 4. Spring MVC: từ địa chỉ web tới phương thức Java

```java
// catalog/web/GraphController.java
@RestController
@RequestMapping(ApiPaths.GRAPHS)
class GraphController {
// …
@Audit("Tạo đồ thị")
@Allow.SpaceAdmin
@PostMapping("/{graph}")
Object create(@PathVariable String space, @PathVariable String graph, @RequestBody GraphForm form) {
    return view(graphs.create(space, graph, form.nickname(), form.schema()));
}
```

Đọc từng nhãn:

| Phần | Nghĩa |
|---|---|
| `@RequestMapping(ApiPaths.GRAPHS)` | Mọi địa chỉ trong lớp bắt đầu bằng `/api/v1.3/graphspaces/{space}/graphs` |
| `@PostMapping("/{graph}")` | Nhận phương thức POST, phần cuối địa chỉ là tên đồ thị |
| `@PathVariable String space` | Lấy chữ ở vị trí `{space}` trong địa chỉ |
| `@RequestBody GraphForm form` | Đổi JSON trong thân yêu cầu thành record |
| `@Allow.SpaceAdmin` | Ai được gọi (mục 6) |
| `@Audit("Tạo đồ thị")` | Ghi vào nhật ký với tên này (trang 2, mục 11) |

Quy ước HTTP mà dự án theo:

| Phương thức | Dùng khi | Gọi lại lần hai thì sao? |
|---|---|---|
| GET | Chỉ đọc | Không sao |
| POST | Tạo mới, hoặc ra lệnh | Có thể thành hai cái |
| PUT | Đặt thành giá trị này | Như gọi một lần |
| DELETE | Xóa | Lần hai báo không có |

**Controller phải mỏng.** Cả phương thức `create` chỉ có một dòng: lấy dữ liệu từ HTTP, gọi dịch vụ, đổi kết quả. Luật "không gian chỉ chứa tối đa N đồ thị" nằm trong `GraphService`. Nhờ vậy, tác vụ nền hay kiểm thử gọi thẳng `GraphService` vẫn được áp đúng luật.

**Tự dạy Spring một kiểu tham số mới.** Rất nhiều địa chỉ có `?page_no=2&page_size=20`. Thay vì lặp lại hai tham số ở mọi nơi, dự án dạy Spring cách tạo ra một `Paging`:

```java
// web/config/PagingArgument.java
public boolean supportsParameter(MethodParameter parameter) {
    return parameter.getParameterType() == Paging.class;
}

@Override
public Paging resolveArgument(
        MethodParameter parameter,
        ModelAndViewContainer container,
        NativeWebRequest request,
        WebDataBinderFactory binders) {
    return new Paging(number(request, "page_no"), number(request, "page_size"));
}
```

Từ đó controller chỉ cần viết `Paging paging`.

## 5. JSON, phong bì và lỗi

Mọi câu trả lời của API có chung một hình dạng, gọi là phong bì:

```json
{"status": 200, "data": {"name": "hoc_tap", "nickname": "Học tập"}, "message": "", "path": ""}
```

Controller không phải tự gói. Một lớp đứng ở cửa ra làm việc đó cho mọi địa chỉ:

```java
// web/config/EnvelopeAdvice.java
return body instanceof Envelope || !request.getURI().getRawPath().startsWith(ApiPaths.ROOT)
        ? body
        : Envelope.ok(body);
```

**Lỗi cũng đi qua một cửa.** Ở trang 1, dịch vụ ném `missing("Không có đồ thị …")` mà không biết gì về HTTP. Đây là nơi lỗi được đổi thành mã trạng thái:

```java
// web/config/ApiErrors.java
return switch (error) {
    case CodedError e -> answer(ErrorStatus.of(e.code()), e.getMessage(), request);
    case MethodArgumentNotValidException e ->
        answer(HttpStatus.BAD_REQUEST, e.getAllErrors().getFirst().getDefaultMessage(), request);
    case HttpMessageNotReadableException e ->
        answer(HttpStatus.BAD_REQUEST, "Dữ liệu gửi lên không đọc được", request);
    case MaxUploadSizeExceededException e -> answer(HttpStatus.CONTENT_TOO_LARGE, "File quá lớn", request);
    case DuplicateKeyException e -> answer(HttpStatus.CONFLICT, "Tên này đã có", request);
    case AccessDeniedException e -> answer(HttpStatus.FORBIDDEN, "Bạn không có quyền làm việc này", request);
    case ErrorResponse e ->
        answer(HttpStatus.valueOf(e.getStatusCode().value()), "Yêu cầu không hợp lệ", request);
    default -> unexpected(error, request);
};
```

Nhánh `default` rất quan trọng. Lỗi không lường trước thì **chi tiết ghi vào nhật ký**, còn người dùng chỉ thấy một câu chung. Trả nguyên dấu vết lỗi ra ngoài là tặng kẻ xấu bản đồ hệ thống.

| Mã | Nghĩa | Ví dụ |
|---|---|---|
| 400 | Bạn gửi sai | Tên có dấu cách |
| 401 | Tôi chưa biết bạn là ai | Chưa đăng nhập |
| 403 | Tôi biết bạn, nhưng bạn không được phép | Người xem đòi xóa |
| 404 | Không có thứ đó | Đồ thị đã bị xóa |
| 409 | Đụng với thứ đang có | Trùng tên |
| 429 | Đang quá nhiều việc, lát nữa quay lại | Hàng chờ đầy |
| 500 | Lỗi của tôi | Lỗi lập trình |
| 502 | Một máy chủ khác mà tôi cần đang không trả lời | Mô hình AI đang tắt |

> **Tự làm.** Mở công cụ nhà phát triển của trình duyệt (F12), thẻ Network, rồi tạo một đồ thị trùng tên. Tìm yêu cầu bị đỏ, đọc mã trạng thái và câu trong `message`.

## 6. Spring Security: hai lớp canh cửa

**Lớp thứ nhất** đứng ngoài cổng: chưa đăng nhập thì không vào được `/api`. Nó là một dãy bộ lọc chạy trước khi yêu cầu tới controller:

```java
// auth/security/SecurityConfig.java
return http.authorizeHttpRequests(rules -> rules.requestMatchers(
                        ApiPaths.ROOT + "/config",
                        ApiPaths.ROOT + "/auth/login",
                        ApiPaths.ROOT + "/auth/status",
                        ApiPaths.ROOT + "/auth/logout",
                        "/actuator/health/**")
                .permitAll()
                .requestMatchers("/actuator/**")
                .access((user, context) -> new AuthorizationDecision(permissions.superAdmin()))
                .requestMatchers("/api/**")
                .authenticated()
                .anyRequest()
                .permitAll())
```

Đọc từ trên xuống, luật nào khớp trước thì dùng. Vài địa chỉ công khai, phần `/actuator` chỉ dành cho quản trị hệ thống, còn lại dưới `/api` phải đăng nhập.

**Lớp thứ hai** đứng trước từng phòng: đã đăng nhập, nhưng có được làm **việc này** với **đồ thị này** không? Đó là nhãn `@Allow.…`. Khi có nhãn `@PreAuthorize`, Spring tạo một lớp bọc quanh controller và kiểm biểu thức trước khi cho vào.

**Lớp thứ ba, tận trong lõi.** Cùng một đồ thị, có người được xem tên nhưng không được xem lương. Địa chỉ web không đủ để biết chuyện đó, nên `GraphSessions` kiểm khi đọc từng đỉnh. Nguyên tắc chung: **kiểm quyền càng gần dữ liệu càng khó lọt**.

**Làm sao để không quên?** Có 199 địa chỉ, chỉ cần quên nhãn ở một chỗ là hở. Dự án không trông vào trí nhớ mà có bài kiểm thử đi qua mọi địa chỉ:

```java
// auth/AllowTest.java
@DisplayName("AUT-15: mỗi địa chỉ API nói rõ ai được gọi, và chỉ nói một lần")
void everyAddressIsGuarded() {
    List<Class<?>> labels = List.of(Allow.class.getDeclaredClasses());
    assertThat(ours()).hasSizeGreaterThan(80);
    List<String> wrong = new ArrayList<>();
    ours().forEach((address, method) -> {
        List<Class<? extends Annotation>> mine = Arrays.stream(
                        method.getMethod().getDeclaredAnnotations())
                .<Class<? extends Annotation>>map(Annotation::annotationType)
                .filter(labels::contains)
                .toList();
        if (mine.size() != 1) {
            wrong.add(address + " có " + mine.size() + " nhãn");
```

**Mật khẩu** không bao giờ được lưu nguyên văn. `PasswordEncoder` băm một chiều kèm muối ngẫu nhiên, nên hai người cùng mật khẩu vẫn ra hai chuỗi khác nhau.

**Đăng nhập bằng tài khoản công ty** (OAuth2, OpenID Connect) và **JWT** cho chương trình khác gọi API đều có trong miền `auth`: `integration/CompanyLogin` nói chuyện với máy chủ của công ty, `application/IdentityLinker` tìm tài khoản tương ứng. Ý chính: dự án không xem mật khẩu công ty của bạn. Bạn đăng nhập ở máy chủ của công ty, nơi đó gửi về một tờ giấy có chữ ký, dự án kiểm chữ ký rồi tìm tài khoản tương ứng.

## 7. Giao dịch: được hết hoặc không được gì

**Nói đơn giản.** Chuyển tiền gồm trừ bên này và cộng bên kia. Mất điện ở giữa mà mới trừ thì hỏng. Giao dịch gói cả hai thành một: chốt thì có cả hai, hỏng thì không có gì.

```java
// catalog/application/GraphService.java
@Transactional
@Override
public Graph create(String space, String name, String nickname, String template) {
    Graph graph = add(space, name, nickname, stores::create);
    events.publishEvent(new GraphCreated(graph, template == null || template.isBlank() ? null : template));
    return graph;
}
// …
private Graph add(String spaceName, String name, String nickname, Consumer<String> fill) {
    Space space = spaces.lock(spaceName).orElseThrow(() -> missing("Không có không gian '%s'", spaceName));
    Names.code("đồ thị", name);
    graphs.findBySpaceAndName(spaceName, name).ifPresent(old -> {
        throw conflict("Đã có đồ thị '%s' mang tên kỹ thuật '%s'. Hãy đặt tên khác", old.nickname(), name);
    });
    int count = graphs.countBySpace(spaceName);
    check(count < space.maxGraphs(), "Không gian '%s' đã đủ %d đồ thị", space.nickname(), space.maxGraphs());
```

**Vì sao phải `spaces.lock` trước khi đếm?** Hãy vẽ hai người cùng tạo đồ thị khi chỉ còn một chỗ:

| Không khóa | Có khóa |
|---|---|
| A đếm được 9/10 | A giữ dòng của không gian, đếm được 9/10 |
| B đếm được 9/10 | B xin giữ, **phải chờ** |
| A tạo, thành 10 | A tạo, thành 10, chốt, nhả |
| B tạo, thành **11**, vượt giới hạn | B được vào, đếm được 10/10, bị từ chối |

Khóa đó là một câu SQL có `for update`:

```java
// catalog/persistence/SpaceRepository.java
/** Đọc và giữ dòng này đến hết giao dịch, để hai người cùng tạo đồ thị không vượt được giới hạn. */
@Query("select * from space where name = :name for update")
Optional<Space> lock(String name);
```

**`@Transactional` hoạt động ra sao?** Spring không sửa mã của bạn. Nó tạo một **lớp bọc** (proxy): ai gọi `create` thì thực ra gọi lớp bọc, lớp bọc mở giao dịch, gọi bạn, rồi chốt hoặc hủy. Chương trình sau mô phỏng đúng như vậy, và cho thấy cái bẫy nổi tiếng nhất:

```java
// Tự gõ: LopBoc.java
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

public class LopBoc {
    interface DichVu {
        void tao(String ten);

        void taoHaiCai();
    }

    static class DichVuThat implements DichVu {
        public void tao(String ten) {
            System.out.println("  ghi " + ten);
            if (ten.isEmpty()) throw new IllegalArgumentException("Thiếu tên");
        }

        public void taoHaiCai() {
            this.tao("một");
            this.tao("hai");
        }
    }

    static DichVu boc(DichVu that) {
        return (DichVu) Proxy.newProxyInstance(LopBoc.class.getClassLoader(), new Class<?>[] {DichVu.class}, (boc, viec, thamSo) -> {
            System.out.println("mở giao dịch cho " + viec.getName());
            try {
                Object ketQua = viec.invoke(that, thamSo);
                System.out.println("chốt");
                return ketQua;
            } catch (InvocationTargetException e) {
                System.out.println("hủy vì: " + e.getCause().getMessage());
                return null;
            }
        });
    }

    public static void main(String[] args) {
        DichVu dichVu = boc(new DichVuThat());
        dichVu.tao("hoc_tap");
        dichVu.tao("");
        dichVu.taoHaiCai();
    }
}
```

```text
mở giao dịch cho tao
  ghi hoc_tap
chốt
mở giao dịch cho tao
  ghi 
hủy vì: Thiếu tên
mở giao dịch cho taoHaiCai
  ghi một
  ghi hai
chốt
```

Nhìn phần cuối: `taoHaiCai` gọi `this.tao` hai lần nhưng **không có** thêm lần mở giao dịch nào. Gọi qua `this` là gọi thẳng vào bên trong, không đi qua lớp bọc.

> **Ba cái bẫy của `@Transactional`:**
> 1. Gọi phương thức cùng lớp qua `this` thì nhãn trên phương thức được gọi không có tác dụng.
> 2. Mặc định chỉ hủy khi có `RuntimeException`. Exception phải khai báo (`throws IOException`) thì vẫn **chốt**.
> 3. Bắt lỗi rồi bỏ qua bên trong thì Spring không biết có lỗi, và chốt luôn.

**Hai kho, một giao dịch?** Tạo đồ thị phải thêm một dòng SQL **và** một thư mục RocksDB. Giao dịch SQL không quản được thư mục. Dự án đăng ký một việc chạy sau khi giao dịch SQL ngã ngũ:

```java
// catalog/application/GraphService.java
private String newStore(Consumer<String> fill) {
    String store = GraphStores.newName();
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
        @Override
        public void afterCompletion(int status) {
            if (status != STATUS_COMMITTED) {
                stores.delete(store);
            }
        }
    });
    fill.accept(store);
    return store;
}
```

Đọc kỹ: thư mục được tạo **trước** khi chốt SQL. SQL không thành thì thư mục bị xóa. Chiều ngược lại, khi xóa đồ thị thì SQL được chốt trước, kho chỉ được ghi tên vào bảng `unused_store` để dọn sau. Cả hai chiều cùng theo một nguyên tắc: **thà thừa rác còn hơn mất dữ liệu**.

## 8. Spring Data JDBC và Flyway

Bạn viết interface, Spring viết phần thực hiện:

```java
// catalog/persistence/GraphRepository.java
public interface GraphRepository extends ListCrudRepository<Graph, Long> {
    Optional<Graph> findBySpaceAndName(String space, String name);

    List<Graph> findBySpaceOrderByName(String space);

    int countBySpace(String space);

    List<Graph> findByChangesNot(Graph.Changes changes);

    /** Tăng phiên bản, đồng thời giữ dòng này đến hết giao dịch: ai muốn đổi cùng đồ thị thì phải chờ. */
    @Modifying
    @Query("update graph set version = version + 1 where id = :id")
    int nextVersion(long id);
```

- `findBySpaceAndName`: Spring đọc **tên phương thức** rồi tự viết câu SQL `where space = ? and name = ?`.
- `@Query`: câu nào phức tạp thì tự viết SQL. `:id` là tham số được gửi riêng, không nối vào chuỗi, nên không bị chèn mã SQL (SQL injection).
- `ListCrudRepository` cho sẵn `save`, `findById`, `deleteById`.

**Vì sao không dùng JPA/Hibernate?** JPA giữ đối tượng "đang được theo dõi" và tự ghi khi thấy đổi. Mạnh, nhưng khó biết câu SQL nào chạy lúc nào. Spring Data JDBC đơn giản hơn: gọi `save` thì mới ghi, đối tượng là record bất biến. Dữ liệu SQL của dự án là các bảng nhỏ và phẳng nên cách đơn giản là đủ.

**Mẹo đáng học: đổi trạng thái kèm điều kiện.** Hai bên cùng muốn đổi một tác vụ, một bên chạy, một bên hủy:

```java
// task/persistence/TaskRepository.java
@Query("""
        update task
        set status = 'RUNNING', updated_at = :now, attempts = attempts + 1
        where id = :id
          and status = 'NEW'
        """)
int start(long id, LocalDateTime now);
```

Câu lệnh chỉ đổi khi trạng thái **vẫn còn là** `NEW`, và trả về số dòng đã đổi. Ra 0 nghĩa là có người nhanh tay hơn. Không cần khóa mà vẫn chỉ một bên thắng.

**Flyway: lịch sử của các bảng.** Mỗi lần đổi cấu trúc bảng là một file mới, đánh số tăng dần:

```sql
-- db/migration/V14__so_lan_chay.sql
-- task: đã bắt đầu chạy bao nhiêu lần mà chưa lần nào kết thúc, để việc làm sập máy chủ không được chạy lại mãi
alter table task add column attempts int default 0 not null;
```

Khi khởi động, Flyway xem cơ sở dữ liệu đã chạy tới số mấy rồi chạy tiếp phần còn thiếu.

> **Quy tắc sống còn.** Đừng bao giờ sửa file đã phát hành. Máy khác đã chạy bản cũ rồi, sửa thì hai nơi khác nhau. Sai thì viết file mới để chữa. Flyway lưu mã kiểm của từng file, sửa là nó từ chối khởi động.

## 9. Sự kiện: báo tin mà không cần biết ai nghe

Đồ thị vừa được tạo. Miền `schema` phải chuẩn bị bộ đếm và áp mẫu cấu trúc. Miền `catalog` nằm dưới nên không được gọi lên. Nó chỉ loan báo:

```java
// catalog/application/GraphService.java
events.publishEvent(new GraphCreated(graph, template == null || template.isBlank() ? null : template));
```

Ai quan tâm thì nghe:

```java
// schema/application/SchemaLifecycle.java
void onGraphCreated(GraphCreated event) {
    Graph graph = event.graph();
    storage.create(graph.id());
    if (event.template() != null) {
        schemas.run(graph, templates.get(graph.space(), event.template()).script());
    }
}
```

Điều dễ hiểu lầm: `@EventListener` chạy **ngay lập tức, cùng luồng, cùng giao dịch**. Mẫu cấu trúc bị sai thì lỗi ném ngược về, và đồ thị cũng không được tạo. Đó là điều ta muốn ở đây.

Có việc thì chỉ nên làm **sau khi** đã chốt chắc chắn:

| Nhãn | Chạy lúc nào | Dùng khi | Ví dụ |
|---|---|---|---|
| `@EventListener` | Ngay, trong cùng giao dịch | Phải thành công cùng nhau | Xóa đồ thị thì xóa luôn biến của nó |
| `@TransactionalEventListener` | Sau khi chốt | Việc không hủy được | Xóa khỏi chỉ mục tìm kiếm Lucene, đánh thức bộ chạy tác vụ |

Nếu đánh thức bộ chạy tác vụ **trước** khi chốt thì nó nhìn vào bảng và chưa thấy tác vụ nào, rồi ngủ tiếp.

## 10. Hẹn giờ

```java
// operations/monitor/application/MetricsRecorder.java
@Scheduled(fixedRateString = "10s")
public synchronized void record() {
```

| Kiểu | Nghĩa |
|---|---|
| `fixedRate` | Cứ 10 giây một lần, tính từ lúc **bắt đầu** |
| `fixedDelay` | Nghỉ 10 giây tính từ lúc **xong** lần trước |
| `cron` | Theo lịch, ví dụ 2 giờ sáng mỗi ngày |

`fixedRate` hợp với việc đo đạc. `fixedDelay` hợp với việc dọn dẹp, vì không bao giờ có hai lần chồng nhau.

> **Hay nhầm.** Các việc `fixedDelay` dùng chung **một** luồng, kể cả khi đã bật luồng ảo. Một việc bị kẹt thì mọi việc `fixedDelay` khác trễ theo, nên việc nào dùng kiểu này cũng phải ngắn. Trong cụm nhiều máy còn một câu hỏi nữa: có phải máy nào cũng chạy không? Dự án chỉ cho máy chính chạy, xem `LeaderOnlySchedules`.

## 11. Actuator và phần còn lại của hệ sinh thái

**Actuator** cho biết ứng dụng khỏe hay không. `/actuator/health` để bộ cân bằng tải hỏi thăm, `/actuator/prometheus` để công cụ giám sát lấy số liệu. Dự án còn đọc các bộ đếm này để vẽ trang Giám sát.

| Phần của Spring | Vai trò ở đây | Học ở |
|---|---|---|
| Spring Session | Cất phiên đăng nhập ở Redis, đổi máy chính không ai bị đăng xuất | Trang 8 |
| Spring Kafka | Gửi thay đổi của đồ thị cho hệ thống khác | Trang 8, 9 |
| Spring Modulith | Canh ranh giới giữa 15 miền | Trang 4 |
| Spring AI | Nói chuyện với mô hình ngôn ngữ | Trang 10 |
| Spring Test | Kiểm thử cả ứng dụng | Trang 11 |

Dự án **không** dùng Spring Batch, Spring Cloud, WebFlux và JPA. Biết vì sao không dùng cũng là một bài học: nhập dữ liệu lớn đã có bộ tác vụ riêng ghi được chỗ đang dở, ứng dụng là một khối nên không cần Spring Cloud, và luồng ảo giúp viết mã tuần tự dễ đọc mà vẫn phục vụ được nhiều người nên không cần WebFlux.

## 12. Bài tập

1. Thêm địa chỉ `GET /graphspaces/{space}/graphs/count` trả về số đồ thị. Bạn cần những nhãn nào? Nếu quên `@Allow` thì bài kiểm thử nào báo?
2. Nhìn `ApiErrors`. Người dùng gửi JSON bị thiếu dấu ngoặc thì nhận mã nào, câu nào?
3. Trong `GraphService.rename` có gọi `nextVersion`, mà `nextVersion` cũng có `@Transactional`. Có bị bẫy số 1 không? Vì sao vẫn đúng?
4. Vì sao `onCreated` ở miền `schema` không dùng `@TransactionalEventListener`?
5. Viết một bean đếm số lần đồ thị được tạo từ lúc máy chủ chạy. Chú ý: nhiều người có thể tạo cùng lúc.

### Lời giải

1. `@Allow.SpaceMember` và `@GetMapping("/count")`. Không cần `@Audit` vì chỉ đọc. Quên `@Allow` thì `AllowTest.everyAddressIsGuarded` báo đúng địa chỉ thiếu.
2. `HttpMessageNotReadableException`, mã 400, câu "Dữ liệu gửi lên không đọc được".
3. Lời gọi bên trong không đi qua lớp bọc thật, nhưng `rename` đã có `@Transactional` nên giao dịch đã mở sẵn và `nextVersion` chạy trong đó. Nếu `rename` không có nhãn thì mới hỏng.
4. Cấu trúc sai thì đồ thị không được tạo ra. Nghe sau khi chốt thì đã muộn: đồ thị có rồi mà cấu trúc không có.
5. Một `@Component` có `private final AtomicLong count` và phương thức `@EventListener void on(GraphCreated event) { count.incrementAndGet(); }`. Dùng `long` thường thì gặp đúng lỗi mất số đếm ở trang 2.

## 13. Nhớ lại nhanh

- Khai thứ mình cần ở hàm khởi tạo, để Spring đưa vào.
- Controller chỉ đổi HTTP thành lời gọi. Luật nằm ở service.
- Lỗi nghiệp vụ ném ra tự nhiên, một chỗ duy nhất đổi thành mã HTTP.
- `@Transactional` là lớp bọc. Gọi qua `this` thì không qua lớp bọc.
- Muốn "đếm rồi mới thêm" cho đúng thì phải khóa trước khi đếm.

[Trang sau](04-thiet-ke.md): vì sao mã được chia thành các miền và các tầng như vậy.
