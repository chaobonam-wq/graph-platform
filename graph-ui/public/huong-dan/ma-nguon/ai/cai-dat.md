# Cửa ra dịch vụ AI và cài đặt

Thuộc module [`ai`](../ai.md).

Trang này có 16 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`ai/package-info.java`](#aipackage-infojava) | Khai báo package | Dùng mô hình ngôn ngữ lớn với đồ thị. |
| [`AiStatusController.java`](#aistatuscontrollerjava) | Controller | Người này dùng được phần AI nào trên đồ thị này, để giao diện không bày ra nút bấm vào là lỗi. |
| [`AiSettingController.java`](#aisettingcontrollerjava) | Controller | Cấu hình AI của cả máy chủ. |
| [`AiOptions.java`](#aioptionsjava) | Service | Lời dặn cho mô hình, và việc có mở cửa cho trợ lý AI bên ngoài hay không. |
| [`ModelSettings.java`](#modelsettingsjava) | Service | Mô hình nào dùng cho việc gì. |
| [`AiOption.java`](#aioptionjava) | Dòng của bảng SQL | Một lựa chọn quản trị viên đã đổi so với mặc định. |
| [`ModelPurpose.java`](#modelpurposejava) | Enum | Những việc cần tới mô hình. |
| [`ModelSetting.java`](#modelsettingjava) | Dòng của bảng SQL | Mô hình dùng cho một việc. |
| [`Prompt.java`](#promptjava) | Enum | Lời dặn cho mô hình ở từng việc. |
| [`Provider.java`](#providerjava) | Enum | Cách nói chuyện với dịch vụ mô hình. |
| [`AiOptionRepository.java`](#aioptionrepositoryjava) | Repository | Các lựa chọn chung về AI, mỗi dòng là một tên và một giá trị. |
| [`ModelSettingRepository.java`](#modelsettingrepositoryjava) | Repository | Mô hình nào dùng cho việc nào, mỗi mục đích một dòng. |
| [`AiGateway.java`](#aigatewayjava) | Bean | Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây. |
| [`ModelErrors.java`](#modelerrorsjava) | Lớp | Đổi lỗi của dịch vụ AI thành câu người dùng hiểu được. |
| [`ModelFactory.java`](#modelfactoryjava) | Cấu hình Spring | Tạo đối tượng Spring AI cho từng mô hình. |
| [`ReasoningFilter.java`](#reasoningfilterjava) | Lớp | Bỏ phần suy nghĩ mà vài mô hình viết ra trước câu trả lời, trong cặp `<think>` và `</think>`. |

## `ai/package-info.java`

Dùng mô hình ngôn ngữ lớn với đồ thị. Miền này không tự đọc hay ghi đồ thị: hỏi thì qua `query` ở chế độ chỉ đọc, ghi thì qua `graphdata` sau khi có người duyệt. Các việc khác hẳn nhau nên chia theo việc trước, bên trong mỗi việc lại chia `web`, `application`, `domain`, `persistence` như mọi miền.

Các thư mục:
- `web`: người này dùng được phần AI nào, hỏi chung cho cả miền
- `ask`: viết câu truy vấn từ câu hỏi bằng lời
- `answer`: trả lời câu hỏi dựa trên đồ thị và tài liệu (GraphRAG)
- `document`: tài liệu của một đồ thị, tìm theo từ và theo nghĩa
- `extract`: tìm đỉnh và cạnh trong văn bản, để người duyệt rồi mới ghi
- `gateway`: cửa duy nhất ra dịch vụ AI, dùng chung cho mọi việc: quản trị viên chọn mô hình nào, dặn nó điều gì, và `AiGateway` gửi câu hỏi đi
- `mcp`: cho trợ lý AI bên ngoài dùng đồ thị

Đọc mã thì bắt đầu từ đây. Hỏi một câu bằng lời:
- `answer.web.AnswerController` mở một luồng SSE rồi gọi `answer.application.AnswerService`
- `ask.application.QueryWriter` nhờ mô hình viết câu Cypher và kiểm tra câu đó; `AnswerService` chạy nó ở chế độ chỉ đọc
- `answer.application.GraphSearch` và `document.application.DocumentSearch` tìm thêm quanh những tên trong câu hỏi
- `gateway.integration.AiGateway` gửi câu hỏi kèm những gì tìm được cho mô hình, và chuyển từng phần câu trả lời về trình duyệt

Bài thử đi hết đường đó: `ai/answer/AnswerTest`.

```java 33
@ApplicationModule(
        allowedDependencies = {
            "query::api",
            "query::model",
            "execution::api",
            "execution::session",
            "execution::traversal",
            "graphdata::api",
            "graphdata::model",
            "schema::api",
            "schema::model",
            "task::api",
            "task::event",
            "task::model",
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "auth::api",
            "auth::event",
            "auth::model",
            "web::api",
            "shared::paging",
            "shared::security",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.ai;
```

- **Dòng 33.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `query::api`, `query::model`, `execution::api`, `execution::session`, `execution::traversal`, `graphdata::api`, `graphdata::model`, `schema::api`, `schema::model`, `task::api`, `task::event`, `task::model`, `catalog::api`, `catalog::event`, `catalog::model`, `auth::api`, `auth::event`, `auth::model`, `web::api`, `shared::paging`, `shared::security`, `shared::text`, `shared::error`.

## `AiStatusController.java`

*Controller, 67 dòng, `ai/web/AiStatusController.java`.*

Người này dùng được phần AI nào trên đồ thị này, để giao diện không bày ra nút bấm vào là lỗi.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).

**Dùng của dự án:** [`DocumentService`](tai-lieu.md#documentservicejava), [`ModelPurpose`](#modelpurposejava), [`AiGateway`](#aigatewayjava), [`AiGateway.Sends`](#aigatewayjava), [`Allow`](../auth/hop-dong.md#allowjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`Access`](../auth/hop-dong.md#accessjava), [`Access.Action`](../auth/hop-dong.md#accessjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ApiPaths`](../web/http.md#apipathsjava).

### Khai báo

```java 22
@RestController
class AiStatusController {
    private final GraphCatalog graphs;
    private final PermissionService permissions;
    private final AiGateway aiGateway;
    private final DocumentService documents;

    AiStatusController(
            GraphCatalog graphs, PermissionService permissions, AiGateway aiGateway, DocumentService documents) {
        this.graphs = graphs;
        this.permissions = permissions;
        this.aiGateway = aiGateway;
        this.documents = documents;
    }
```

- **Dòng 22.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 24.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 25.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 26.** `aiGateway`: [`AiGateway`](#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.
- **Dòng 27.** `documents`: [`DocumentService`](tai-lieu.md#documentservicejava). Tài liệu của một đồ thị.
- **Dòng 29.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 31.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `AiStatusController.status`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/ai-status`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 37
@Allow.GraphReader
@GetMapping(ApiPaths.GRAPH + "/ai-status")
Object status(@PathVariable String space, @PathVariable String graph) {
    Graph target = graphs.get(space, graph);
    Access access = permissions.on(space, graph);
    return Map.of(
            "chat",
            ready(access.execute(), "chạy truy vấn trên đồ thị này", ModelPurpose.CHAT),
            "extract",
            ready(access.some(Action.WRITE), "ghi vào đồ thị này", ModelPurpose.EXTRACT),
            "schema",
            ready(access.keeps(), "sửa cấu trúc của đồ thị này", ModelPurpose.EXTRACT),
            "embedding",
            ready(true, "", ModelPurpose.EMBEDDING),
            "documents",
            Map.of("readable", documents.readable(target), "writable", documents.writable(target)),
            "proposals",
            Map.of("all", access.whole(Action.READ), "writable", access.some(Action.WRITE)));
}
```

- **Dòng 37.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 38.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/ai-status`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 39.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 42.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 44.** [`AiStatusController.ready`](#aistatuscontrollerready): Thiếu quyền thì nói thiếu quyền trước, vì người đó có đợi quản trị viên bật mô hình cũng không dùng được. [`Access.execute`](../auth/hop-dong.md#accessexecute): Có được chạy câu truy vấn và thuật toán không.
- **Dòng 46.** [`Access.some`](../auth/hop-dong.md#accesssome): Có được làm việc này với ít nhất một loại không.
- **Dòng 48.** [`Access.keeps`](../auth/hop-dong.md#accesskeeps): Được đổi cả schema: người ghi và xóa được mọi thứ.
- **Dòng 54.** [`Access.whole`](../auth/hop-dong.md#accesswhole): Có được làm việc này với mọi loại, kể cả những loại sau này mới khai báo, và không bị giấu thuộc tính nào không.

### `AiStatusController.ready`

Thiếu quyền thì nói thiếu quyền trước, vì người đó có đợi quản trị viên bật mô hình cũng không dùng được.

*Ai gọi: [`AiStatusController.status`](#aistatuscontrollerstatus).*

```java 58
private Map<String, Object> ready(boolean allowed, String right, ModelPurpose modelPurpose) {
    Optional<String> obstacle =
            allowed ? aiGateway.obstacle(modelPurpose, Sends.DATA) : Optional.of("Bạn chưa có quyền " + right);
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("available", obstacle.isEmpty());
    view.put("model", aiGateway.name(modelPurpose).orElse(null));
    view.put("reason", obstacle.orElse(null));
    return view;
}
```

- **Dòng 60.** Thiếu quyền thì nói thiếu quyền trước. `of` của `Optional`: gói một giá trị chắc chắn có. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 62.** `isEmpty` của `Optional`: có phải là không có giá trị không.
- **Dòng 63.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. [`AiGateway.name`](#aigatewayname): Tên mô hình sẽ làm việc này, hoặc rỗng nếu chưa bật.

## `AiSettingController.java`

*Controller, 117 dòng, `ai/gateway/web/AiSettingController.java`.*

Cấu hình AI của cả máy chủ. Khóa dịch vụ chỉ nhận vào, không bao giờ trả ra.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AiOptions`](#aioptionsjava), [`ModelSettings`](#modelsettingsjava), [`ModelSettings.Form`](#modelsettingsjava), [`ModelPurpose`](#modelpurposejava), [`ModelSetting`](#modelsettingjava), [`Prompt`](#promptjava), [`AiGateway`](#aigatewayjava), [`Allow`](../auth/hop-dong.md#allowjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 26
@RestController
@RequestMapping(ApiPaths.ROOT + "/settings/ai")
class AiSettingController {
    private final ModelSettings settings;
    private final AiOptions options;
    private final AiGateway aiGateway;

    AiSettingController(ModelSettings settings, AiOptions options, AiGateway aiGateway) {
        this.settings = settings;
        this.options = options;
        this.aiGateway = aiGateway;
    }
```

- **Dòng 26.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 27.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.ROOT + "/settings/ai"`.
- **Dòng 29.** `settings`: [`ModelSettings`](#modelsettingsjava). Mô hình nào dùng cho việc gì.
- **Dòng 30.** `options`: [`AiOptions`](#aioptionsjava). Lời dặn cho mô hình, và việc có mở cửa cho trợ lý AI bên ngoài hay không.
- **Dòng 31.** `aiGateway`: [`AiGateway`](#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.

### `AiSettingController.PromptForm`

```java 39
record PromptForm(String content) {}
```

- **Dòng 39.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `AiSettingController.McpForm`

```java 41
record McpForm(boolean open) {}
```

### `AiSettingController.get`

*Địa chỉ: `GET /api/v1.3/settings/ai`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 43
@Allow.SuperAdmin
@GetMapping
Object get() {
    return Map.of(
            "models",
            settings.all().stream().map(AiSettingController::view).toList(),
            "prompts",
            Arrays.stream(Prompt.values()).map(this::view).toList(),
            "mcp",
            options.mcp());
}
```

- **Dòng 43.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 44.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 48.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 50.** `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền.
- **Dòng 51.** `"mcp",`: Trang cài đặt lấy mọi thứ trong một lần gọi.
- **Dòng 52.** [`AiOptions.mcp`](#aioptionsmcp): Trợ lý AI bên ngoài có được dùng máy chủ này không.

### `AiSettingController.save`

*Địa chỉ: `PUT /api/v1.3/settings/ai/models/{purpose}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 55
@Audit("Đổi mô hình AI")
@Allow.SuperAdmin
@PutMapping("/models/{purpose}")
Object save(@PathVariable ModelPurpose purpose, @RequestBody Form form) {
    return view(settings.save(purpose, form));
}
```

- **Dòng 55.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đổi mô hình AI".
- **Dòng 56.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 57.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/models/{purpose}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 58.** [`@PathVariable`](../annotation.md#pathvariable) trên `purpose`: Lấy từ phần `{…}` cùng tên trong địa chỉ. [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `AiSettingController.delete`

*Địa chỉ: `DELETE /api/v1.3/settings/ai/models/{purpose}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 62
@Audit("Bỏ mô hình AI")
@Allow.SuperAdmin
@DeleteMapping("/models/{purpose}")
void delete(@PathVariable ModelPurpose purpose) {
    settings.delete(purpose);
}
```

- **Dòng 62.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Bỏ mô hình AI".
- **Dòng 63.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 64.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/models/{purpose}`, tính tiếp từ địa chỉ gốc của controller.

### `AiSettingController.test`

Gọi thử một cấu hình chưa lưu.

*Địa chỉ: `POST /api/v1.3/settings/ai/models/{purpose}/test`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 70
@Audit("Thử mô hình AI")
@Allow.SuperAdmin
@PostMapping("/models/{purpose}/test")
Object test(@PathVariable ModelPurpose purpose, @RequestBody Form form) {
    return aiGateway.trial(settings.draft(purpose, form));
}
```

- **Dòng 70.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Thử mô hình AI".
- **Dòng 71.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 72.** `@PostMapping("/models/{purpose}/test")`: `draft` kiểm và ghép như lúc lưu nhưng không lưu. Thử được rồi mới bấm **Lưu**. [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/models/{purpose}/test`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 74.** [`AiGateway.trial`](#aigatewaytrial): Gọi thử một cấu hình, kể cả khi chưa bật: chỉ gửi đi một câu viết sẵn, không có dữ liệu nào của người dùng. [`ModelSettings.draft`](#modelsettingsdraft): Kiểm tra những gì người dùng nhập, trả về dòng sẽ được lưu.

### `AiSettingController.prompt`

*Địa chỉ: `PUT /api/v1.3/settings/ai/prompts/{prompt}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 77
@Audit("Sửa lời dặn cho AI")
@Allow.SuperAdmin
@PutMapping("/prompts/{prompt}")
Object prompt(@PathVariable Prompt prompt, @RequestBody PromptForm form) {
    options.customize(prompt, form.content());
    return view(prompt);
}
```

- **Dòng 77.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa lời dặn cho AI".
- **Dòng 78.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 79.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/prompts/{prompt}`, tính tiếp từ địa chỉ gốc của controller.

### `AiSettingController.mcp`

*Địa chỉ: `PUT /api/v1.3/settings/ai/mcp`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 85
@Audit("Bật tắt máy chủ MCP")
@Allow.SuperAdmin
@PutMapping("/mcp")
void mcp(@RequestBody McpForm form) {
    options.mcp(form.open());
}
```

- **Dòng 85.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Bật tắt máy chủ MCP".
- **Dòng 86.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 87.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/mcp`, tính tiếp từ địa chỉ gốc của controller.

### `AiSettingController.view`

*Ai gọi: [`AiSettingController.get`](#aisettingcontrollerget), [`AiSettingController.save`](#aisettingcontrollersave).*

```java 92
private static Map<String, Object> view(ModelSetting setting) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("purpose", setting.purpose());
    view.put("provider", setting.provider());
    view.put("base_url", setting.baseUrl());
    view.put("model", setting.model());
    view.put("has_key", setting.secret() != null);
    view.put("enabled", setting.enabled());
    view.put("share_data", setting.shareData());
    view.put("updated_by", setting.updatedBy());
    view.put("updated_at", setting.updatedAt());
    return view;
}
```

- **Dòng 98.** `view.put("has_key", setting.secret() != null);`: Chỉ nói **có** khóa hay không. Khóa không bao giờ quay lại trình duyệt.

### `AiSettingController.view (2)`

*Ai gọi: [`AiSettingController.get`](#aisettingcontrollerget), [`AiSettingController.prompt`](#aisettingcontrollerprompt).*

```java 106
private Map<String, Object> view(Prompt prompt) {
    return Map.of(
            "name",
            prompt,
            "title",
            prompt.title(),
            "content",
            options.prompt(prompt),
            "customized",
            options.customized(prompt).isPresent());
}
```

- **Dòng 113.** [`AiOptions.prompt`](#aioptionsprompt): Lời dặn đang dùng.
- **Dòng 115.** `isPresent` của `Optional`: có giá trị không. [`AiOptions.customized`](#aioptionscustomized): Lời dặn quản trị viên đã sửa, hoặc rỗng nếu đang dùng bản có sẵn.

## `AiOptions.java`

*Service, 81 dòng, `ai/gateway/application/AiOptions.java`.*

Lời dặn cho mô hình, và việc có mở cửa cho trợ lý AI bên ngoài hay không.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Locale` (ngôn ngữ và vùng), `Optional` (có thể có, có thể không, thay cho trả về null).

**Dùng của dự án:** [`AiOption`](#aioptionjava), [`Prompt`](#promptjava), [`AiOptionRepository`](#aioptionrepositoryjava), [`CurrentUser`](../auth/hop-dong.md#currentuserjava).

### Khai báo

```java 20
@Service
public class AiOptions {
    private static final int LONGEST = 20_000;
    private static final String MCP = "mcp";

    private final AiOptionRepository options;

    AiOptions(AiOptionRepository options) {
        this.options = options;
    }
```

- **Dòng 20.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 22.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 25.** `options`: [`AiOptionRepository`](#aioptionrepositoryjava). Các lựa chọn chung về AI, mỗi dòng là một tên và một giá trị.

### `AiOptions.prompt`

Lời dặn đang dùng.

*Ai gọi: [`AnswerService.answer`](tra-loi.md#answerserviceanswer), [`AnswerService.plan`](tra-loi.md#answerserviceplan), [`QueryWriter.prepare`](viet-cau.md#querywriterprepare), [`SchemaSuggester.suggest`](rut-trich.md#schemasuggestersuggest), [`TextExtractor.instructions`](rut-trich.md#textextractorinstructions), [`AiSettingController.view`](#aisettingcontrollerview-2).*

```java 32
public String prompt(Prompt prompt) {
    return customized(prompt).orElseGet(() -> text(name(prompt)));
}
```

- **Dòng 33.** `customized(prompt).orElseGet(() -> text(name(prompt)))`: Có bản đã sửa thì dùng, không thì đọc bản có sẵn. `orElseGet` chỉ đọc file khi thật sự cần. `orElseGet` của `Optional`: có thì lấy ra, không có thì mới đi tính. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `AiOptions.customized`

Lời dặn quản trị viên đã sửa, hoặc rỗng nếu đang dùng bản có sẵn.

*Ai gọi: [`AiOptions.prompt`](#aioptionsprompt), [`AiSettingController.view`](#aisettingcontrollerview-2).*

```java 37
public Optional<String> customized(Prompt prompt) {
    return options.findByName(name(prompt)).map(AiOption::content);
}
```

- **Dòng 38.** `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.

### `AiOptions.customize`

- `content`: chữ trống là quay về bản có sẵn

*Ai gọi: [`AiSettingController.prompt`](#aisettingcontrollerprompt).*

```java 42
@Transactional
public void customize(Prompt prompt, String content) {
    String text = content == null ? "" : content.strip();
    check(text.length() <= LONGEST, "Lời dặn dài tối đa %d ký tự", LONGEST);
    set(name(prompt), text.isEmpty() || text.equals(text(name(prompt))) ? null : text);
}
```

- **Dòng 42.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 44.** `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 45.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 46.** Sửa về y như bản có sẵn thì xóa dòng đi. Nhờ vậy bản mới của ứng dụng có lời dặn tốt hơn thì người chưa sửa được hưởng ngay.

### `AiOptions.mcp`

Trợ lý AI bên ngoài có được dùng máy chủ này không. Mặc định là không.

Có dòng tên `mcp` là mở, không có là đóng. Mặc định an toàn: quên cấu hình nghĩa là đóng.

*Ai gọi: [`AiSettingController.get`](#aisettingcontrollerget), [`McpGate.doFilterInternal`](mcp.md#mcpgatedofilterinternal).*

```java 50
public boolean mcp() {
    return options.findByName(MCP).isPresent();
}
```

### `AiOptions.mcp (2)`

*Ai gọi: [`AiSettingController.mcp`](#aisettingcontrollermcp). Kiểm thử gọi thẳng: `McpTest`.*

```java 54
@Transactional
public void mcp(boolean open) {
    set(MCP, open ? "open" : null);
}
```

- **Dòng 54.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `AiOptions.set`

*Ai gọi: [`AiOptions.customize`](#aioptionscustomize), [`AiOptions.mcp`](#aioptionsmcp-2).*

```java 59
private void set(String name, String content) {
    Optional<AiOption> old = options.findByName(name);
    if (content == null) {
        old.ifPresent(options::delete);
    } else {
        options.save(new AiOption(
                old.map(AiOption::id).orElse(null), name, content, CurrentUser.name(), LocalDateTime.now()));
    }
}
```

- **Dòng 62.** `ifPresent` của `Optional`: có thì làm, không có thì thôi. `delete` của `CrudRepository`: xóa dòng này.
- **Dòng 64.** `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó.
- **Dòng 65.** `old.map(AiOption::id).orElse(null)`: Spring Data JDBC nhìn `id`: có thì `UPDATE`, không thì `INSERT`. `now` của `LocalDateTime`: giờ hiện tại của máy chủ.

### `AiOptions.name`

*Ai gọi: [`AiOptions.prompt`](#aioptionsprompt), [`AiOptions.customized`](#aioptionscustomized), [`AiOptions.customize`](#aioptionscustomize).*

```java 69
private static String name(Prompt prompt) {
    return prompt.name().toLowerCase(Locale.ROOT);
}
```

- **Dòng 70.** `toLowerCase` của `String`: đổi về chữ thường.

### `AiOptions.text`

Một đoạn chữ viết sẵn cho mô hình, nằm trong thư mục `ai` của chương trình.

*Ai gọi: [`AnswerService.answer`](tra-loi.md#answerserviceanswer), [`QueryWriter.prepare`](viet-cau.md#querywriterprepare), [`AiOptions.prompt`](#aioptionsprompt), [`AiOptions.customize`](#aioptionscustomize), [`GraphTools.describeGraph`](mcp.md#graphtoolsdescribegraph), [`McpConfig.instructions`](mcp.md#mcpconfiginstructions).*

```java 74
public static String text(String name) {
    try (InputStream in = AiOptions.class.getResourceAsStream("/ai/" + name + ".txt")) {
        return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 75.** `getResourceAsStream("/ai/" + name + ".txt")`: Đọc file nằm trong file jar, ở `src/main/resources/ai/`. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 77.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

## `ModelSettings.java`

*Service, 128 dòng, `ai/gateway/application/ModelSettings.java`.*

Mô hình nào dùng cho việc gì.

**Mượn từ thư viện**

- Mạng: `URI` (địa chỉ đã tách thành từng phần), `URISyntaxException` (địa chỉ viết sai).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).

**Dùng của dự án:** [`ModelPurpose`](#modelpurposejava), [`ModelSetting`](#modelsettingjava), [`Provider`](#providerjava), [`ModelSettingRepository`](#modelsettingrepositoryjava), [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`Secrets`](../shared/chung.md#secretsjava).

### Khai báo

```java 22
@Service
public class ModelSettings {
```

- **Dòng 22.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 28.** `settings`: [`ModelSettingRepository`](#modelsettingrepositoryjava). Mô hình nào dùng cho việc nào, mỗi mục đích một dòng.
- **Dòng 29.** `secrets`: [`Secrets`](../shared/chung.md#secretsjava). Mã hóa những bí mật phải lưu lại để dùng, như mật khẩu của nguồn dữ liệu hay khóa của dịch vụ AI.

### `ModelSettings.Form`

- `key`: null là giữ khóa đang lưu, chữ trống là bỏ khóa

```java 25
public record Form(
        Provider provider, String baseUrl, String model, String key, boolean enabled, boolean shareData) {}
```

### `ModelSettings.all`

*Ai gọi: [`AiSettingController.get`](#aisettingcontrollerget).*

```java 36
public List<ModelSetting> all() {
    return settings.findAll();
}
```

- **Dòng 37.** `findAll` của `ListCrudRepository`: đọc mọi dòng của bảng.

### `ModelSettings.find`

Mô hình sẽ làm việc này, hoặc rỗng nếu chưa có hay chưa bật.

*Ai gọi: [`AiGateway.obstacle`](#aigatewayobstacle), [`AiGateway.name`](#aigatewayname), [`AiGateway.room`](#aigatewayroom), [`AiGateway.allowed`](#aigatewayallowed).*

```java 41
public Optional<ModelSetting> find(ModelPurpose modelPurpose) {
    Optional<ModelSetting> own = settings.findByPurpose(modelPurpose);
    // Đã khai báo riêng mà đang tắt nghĩa là quản trị viên không muốn việc này chạy, nên không lấy mô hình khác
    // thay vào.
    if (own.isEmpty() && modelPurpose != ModelPurpose.EMBEDDING) {
        own = settings.findByPurpose(ModelPurpose.CHAT);
    }
    return own.filter(ModelSetting::enabled);
}
```

- **Dòng 45.** Chỉ cần khai một mô hình trả lời là ba việc đều chạy.
- **Dòng 48.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.

### `ModelSettings.key`

Khóa dịch vụ, chữ trống nếu dịch vụ không cần khóa.

*Ai gọi: [`ModelFactory.options`](#modelfactoryoptions), [`ModelFactory.embeddingOptions`](#modelfactoryembeddingoptions).*

```java 52
public String key(ModelSetting setting) {
    return setting.secret() == null ? "" : secrets.open(setting.secret());
}
```

- **Dòng 53.** `secrets.open(setting.secret())`: Giải mã bằng khóa chủ của máy chủ, xem [`Secrets`](../shared/chung.md#secretsjava).

### `ModelSettings.save`

*Ai gọi: [`AiSettingController.save`](#aisettingcontrollersave). Kiểm thử gọi thẳng: `AnswerTest`, `StreamTest`, `AskTest`, `DocumentTest` và 2 lớp khác.*

```java 56
@Transactional
public ModelSetting save(ModelPurpose modelPurpose, Form form) {
    return settings.save(draft(modelPurpose, form));
}
```

- **Dòng 56.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 58.** [`ModelSettings.draft`](#modelsettingsdraft): Kiểm tra những gì người dùng nhập, trả về dòng sẽ được lưu.

### `ModelSettings.delete`

*Ai gọi: [`AiSettingController.delete`](#aisettingcontrollerdelete). Kiểm thử gọi thẳng: `AiGatewayTest`.*

```java 61
public void delete(ModelPurpose modelPurpose) {
    settings.delete(settings.findByPurpose(modelPurpose)
            .orElseThrow(() -> missing("Chưa có mô hình riêng để %s", modelPurpose.title())));
}
```

- **Dòng 63.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `ModelSettings.draft`

Kiểm tra những gì người dùng nhập, trả về dòng sẽ được lưu.

*Ai gọi: [`ModelSettings.save`](#modelsettingssave), [`AiSettingController.test`](#aisettingcontrollertest).*

```java 67
public ModelSetting draft(ModelPurpose modelPurpose, Form form) {
    check(form.provider() != null, "Chưa chọn loại dịch vụ");
    check(
            modelPurpose != ModelPurpose.EMBEDDING || form.provider() != Provider.ANTHROPIC,
            "Anthropic không có mô hình đổi chữ thành vector, hãy chọn dịch vụ khác cho việc tìm theo nghĩa");
    String address = address(form);
    String model = form.model() == null ? "" : form.model().strip();
    check(!model.isEmpty(), "Chưa nhập tên mô hình");
    check(model.length() <= 200, "Tên mô hình dài tối đa 200 ký tự");
    ModelSetting old = settings.findByPurpose(modelPurpose).orElse(null);
    String secret = old == null ? null : old.secret();
    if (form.key() != null) {
        String key = form.key().strip();
        check(
                key.chars().allMatch(c -> c > ' ' && c < 127),
                "Khóa dịch vụ chỉ gồm chữ không dấu, số và ký hiệu, hãy chép lại");
        secret = key.isEmpty() ? null : secrets.lock(key);
    } else if (secret != null && form.provider() == Provider.OLLAMA && old.provider() != Provider.OLLAMA) {
        // Ollama không cần khóa, nên bỏ khóa của dịch vụ cũ chứ không bắt nhập lại, và cũng không gửi nó đi đâu.
        secret = null;
    } else if (secret != null) {
        // Đổi địa chỉ mà vẫn dùng khóa đang lưu thì khóa sẽ bị gửi tới một nơi khác.
        check(
                old.provider() == form.provider() && old.baseUrl().equals(address),
                "Đã đổi dịch vụ hoặc địa chỉ, hãy nhập lại khóa");
    }
    check(form.provider() != Provider.ANTHROPIC || secret != null, "Anthropic cần có khóa dịch vụ");
    return new ModelSetting(
            old == null ? null : old.id(),
            modelPurpose,
            form.provider(),
            address,
            model,
            secret,
            form.enabled(),
            form.shareData(),
            CurrentUser.name(),
            LocalDateTime.now());
}
```

- **Dòng 68.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 80.** `check(`: Chép từ trang web hay dính dấu cách lạ. Dính vào thì dịch vụ trả 401 mà không ai hiểu vì sao.
- **Dòng 81.** `chars` của `String`: đi qua từng ký tự.
- **Dòng 89.** `check(`: Không có dòng này thì đổi địa chỉ sang máy của kẻ xấu, bấm **Gọi thử**, là khóa đang lưu bị gửi tới đó.

### `ModelSettings.address`

*Ai gọi: [`ModelSettings.draft`](#modelsettingsdraft).*

```java 107
private static String address(Form form) {
    if (form.baseUrl() == null || form.baseUrl().isBlank()) {
        return form.provider().address();
    }
    String address = form.baseUrl().strip().replaceAll("/+$", "");
    try {
        URI uri = new URI(address);
        boolean web = "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
        if (web
                && uri.getHost() != null
                && uri.getRawUserInfo() == null
                && uri.getRawQuery() == null
                && uri.getRawFragment() == null
                && address.length() <= 500) {
            return address;
        }
    } catch (URISyntaxException e) {
        // Báo lỗi chung ở dưới.
    }
    throw bad("Địa chỉ dịch vụ phải có dạng http://máy:cổng/đường-dẫn hoặc https://…");
}
```

- **Dòng 108.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 109.** [`Provider.address`](#provideraddress): Địa chỉ dùng khi người dùng để trống.
- **Dòng 111.** `replaceAll` của `String`: thay mọi chỗ khớp mẫu.
- **Dòng 114.** `equalsIgnoreCase` của `String`: so chuỗi không phân biệt hoa thường.
- **Dòng 117.** `uri.getRawUserInfo() == null`: Không nhận dạng `http://ten:matkhau@may`, vì địa chỉ được hiện ra và ghi nhật ký.

### `ModelSettings.settings`

```java 28
private final ModelSettingRepository settings;
```

### `ModelSettings.secrets`

```java 29
private final Secrets secrets;
```

### `ModelSettings.ModelSettings`

```java 31
ModelSettings(ModelSettingRepository settings, Secrets secrets) {
    this.settings = settings;
    this.secrets = secrets;
}
```

## `AiOption.java`

*Dòng của bảng SQL, 9 dòng, `ai/gateway/domain/AiOption.java`.*

Một lựa chọn quản trị viên đã đổi so với mặc định.

Chỉ có dòng nào **khác mặc định** mới nằm trong bảng. Bảng trống là mọi thứ đang theo mặc định.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 8
@Table
public record AiOption(@Id Long id, String name, String content, String updatedBy, LocalDateTime updatedAt) {}
```

- **Dòng 8.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `ai_option`.
- **Dòng 9.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

## `ModelPurpose.java`

*Enum, 26 dòng, `ai/gateway/domain/ModelPurpose.java`.*

Những việc cần tới mô hình. Việc nào cũng chọn mô hình riêng được, vì mô hình rẻ đủ để trò chuyện chưa chắc viết đúng câu truy vấn.

### Khai báo

```java 7
public enum ModelPurpose {
    /** Trả lời câu hỏi. QUERY và EXTRACT chưa chọn mô hình riêng thì dùng chung mô hình này. */
    CHAT("trả lời câu hỏi"),
    /** Viết câu truy vấn. */
    QUERY("viết câu truy vấn"),
    /** Tìm đỉnh và cạnh trong văn bản, gợi ý schema. */
    EXTRACT("dựng đồ thị từ văn bản"),
    /** Đổi chữ thành vector. Đây là loại mô hình khác hẳn nên không dùng chung được. */
    EMBEDDING("tìm theo nghĩa");

    private final String title;

    ModelPurpose(String title) {
        this.title = title;
    }
```

- **Dòng 7.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.
- **Dòng 15.** `EMBEDDING("tìm theo nghĩa");`: Mô hình loại này nhận chữ, trả ra một dãy số. Nó không viết được câu nào.

### `ModelPurpose.title`

*Ai gọi: [`ModelSettings.delete`](#modelsettingsdelete), [`AiGateway.obstacle`](#aigatewayobstacle).*

```java 23
public String title() {
    return title;
}
```

## `ModelSetting.java`

*Dòng của bảng SQL, 25 dòng, `ai/gateway/domain/ModelSetting.java`.*

Mô hình dùng cho một việc.

- `secret`: khóa dịch vụ đã mã hóa, null là dịch vụ không cần khóa
- `enabled`: chưa bật thì không có gì được gửi ra ngoài
- `shareData`: cho gửi cả nội dung của tài liệu, của đỉnh và cạnh; không thì chỉ gửi câu hỏi và schema

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 14
@Table
public record ModelSetting(
        @Id Long id,
        ModelPurpose purpose,
        Provider provider,
        String baseUrl,
        String model,
        String secret,
        boolean enabled,
        boolean shareData,
        String updatedBy,
        LocalDateTime updatedAt) {}
```

- **Dòng 14.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `model_setting`.
- **Dòng 16.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.
- **Dòng 21.** `String secret`: Bản đã mã hóa. Khóa thật chỉ được mở ra ở [`ModelSettings.key`](#modelsettingskey), ngay trước lúc gọi dịch vụ.

## `Prompt.java`

*Enum, 23 dòng, `ai/gateway/domain/Prompt.java`.*

Lời dặn cho mô hình ở từng việc. Quản trị viên sửa được; schema và dữ liệu thì luôn do chương trình ghép thêm vào sau.

Tên viết thường của mỗi mục là tên file lời dặn: `QUERY` ứng với `src/main/resources/ai/query.txt`.

### Khai báo

```java 7
public enum Prompt {
    QUERY("Viết câu truy vấn"),
    PLAN("Đọc hiểu câu hỏi"),
    ANSWER("Trả lời câu hỏi"),
    EXTRACT("Tìm đỉnh và cạnh trong văn bản"),
    SCHEMA("Gợi ý cấu trúc từ văn bản");

    private final String title;

    Prompt(String title) {
        this.title = title;
    }
```

### `Prompt.title`

*Ai gọi: [`AiSettingController.view`](#aisettingcontrollerview-2).*

```java 20
public String title() {
    return title;
}
```

## `Provider.java`

*Enum, 31 dòng, `ai/gateway/domain/Provider.java`.*

Cách nói chuyện với dịch vụ mô hình.

### Khai báo

```java 4
public enum Provider {
    /** Mọi dịch vụ theo cách gọi của OpenAI: OpenAI, vLLM, LM Studio, DeepSeek, Gemini… */
    OPENAI("https://api.openai.com/v1", 40_000),
    /** Ollama chạy trên máy của mình, cũng theo cách gọi của OpenAI. */
    OLLAMA("http://localhost:11434/v1", 4_000),
    ANTHROPIC("https://api.anthropic.com", 40_000);

    private final String address;
    private final int room;

    Provider(String address, int room) {
        this.address = address;
        this.room = room;
    }
```

- **Dòng 8.** `OLLAMA("http://localhost:11434/v1", 4_000),`: 4.000 ký tự, bằng một phần mười dịch vụ trên mạng.

### `Provider.address`

Địa chỉ dùng khi người dùng để trống.

*Ai gọi: [`ModelSettings.address`](#modelsettingsaddress).*

```java 20
public String address() {
    return address;
}
```

### `Provider.room`

Nên đưa nhiều nhất bao nhiêu ký tự dữ liệu trong một câu hỏi. Mô hình chạy trên máy mình chỉ nhớ được vài nghìn chữ, đưa quá thì nó không trả lời, mà đưa gần đủ thì phải chờ rất lâu.

*Ai gọi: [`AiGateway.room`](#aigatewayroom). Kiểm thử gọi thẳng: `AnswerTest`.*

```java 28
public int room() {
    return room;
}
```

## `AiOptionRepository.java`

*Repository, 10 dòng, `ai/gateway/persistence/AiOptionRepository.java`.*

Các lựa chọn chung về AI, mỗi dòng là một tên và một giá trị.

Đọc ghi bảng chứa những lựa chọn đã đổi so với mặc định, tìm theo tên.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`AiOption`](#aioptionjava).

### Khai báo

```java 8
public interface AiOptionRepository extends ListCrudRepository<AiOption, Long> {
    Optional<AiOption> findByName(String name);
}
```

- **Dòng 8.** `extends`: `ListCrudRepository<AiOption, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 9.** `findByName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from ai_option where name = :name`. Ai gọi: [`AiOptions.customized`](#aioptionscustomized), [`AiOptions.mcp`](#aioptionsmcp), [`AiOptions.set`](#aioptionsset).

## `ModelSettingRepository.java`

*Repository, 11 dòng, `ai/gateway/persistence/ModelSettingRepository.java`.*

Mô hình nào dùng cho việc nào, mỗi mục đích một dòng.

Đọc ghi bảng `model_setting`: mỗi việc (trò chuyện, viết câu truy vấn, đọc văn bản, tính vector) một dòng.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`ModelPurpose`](#modelpurposejava), [`ModelSetting`](#modelsettingjava).

### Khai báo

```java 9
public interface ModelSettingRepository extends ListCrudRepository<ModelSetting, Long> {
    Optional<ModelSetting> findByPurpose(ModelPurpose modelPurpose);
}
```

- **Dòng 9.** `extends`: `ListCrudRepository<ModelSetting, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 10.** `findByPurpose`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from model_setting where purpose = :modelPurpose`. Ai gọi: [`ModelSettings.find`](#modelsettingsfind), [`ModelSettings.delete`](#modelsettingsdelete), [`ModelSettings.draft`](#modelsettingsdraft).

## `AiGateway.java`

*Bean, 321 dòng, `ai/gateway/integration/AiGateway.java`.*

Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.

Mọi thứ gửi ra dịch vụ AI đều đi qua lớp này. Muốn biết dữ liệu nào rời khỏi máy chủ, chỉ cần đọc một file.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Optional` (có thể có, có thể không, thay cho trả về null).
- Nhiều luồng cùng chạy: `Semaphore` (số chỗ có hạn, ai đến sau phải chờ), `TimeUnit` (đơn vị thời gian).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì), `Supplier` (không nhận gì, trả một thứ, chỉ tính khi được hỏi).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Gọi mô hình AI (Spring AI): `AssistantMessage` (lời của mô hình), `Message` (một lời trong cuộc nói chuyện), `SystemMessage` (lời dặn chung cho mô hình), `UserMessage` (lời của người dùng), `FinishReasonCategory` (vì sao mô hình dừng: xong, hết chỗ, từ chối), `ChatResponse` (câu trả lời), `Generation` (một phương án trả lời), `Prompt` (cả gói gửi cho mô hình), `BeanOutputConverter` (bảo mô hình trả JSON đúng kiểu Java rồi đọc lại), `Embedding` (một vector).
- JSON (Jackson): `JacksonException` (JSON hỏng hoặc sai kiểu), `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`ModelSettings`](#modelsettingsjava), [`ModelPurpose`](#modelpurposejava), [`ModelSetting`](#modelsettingjava), [`Provider`](#providerjava).

### Khai báo

```java 37
@Component
public class AiGateway {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int TRIES = 2;
    private static final int PATIENCE = 20;
    private static final int LONGEST_VECTOR = 4096;
```

- **Dòng 37.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 39.** `JSON`: đọc và viết JSON. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng.
- **Dòng 84.** `settings`: [`ModelSettings`](#modelsettingsjava). Mô hình nào dùng cho việc gì.
- **Dòng 85.** `clients`: [`ModelFactory`](#modelfactoryjava). Tạo đối tượng Spring AI cho từng mô hình.
- **Dòng 86.** `slots`: số chỗ có hạn, ai đến sau phải chờ.

### `AiGateway.Sends`

Thứ được gửi đi. Mỗi thứ quản trị viên phải cho phép riêng.

```java 45
public enum Sends {
    /** Câu hỏi và schema: tên các loại, các thuộc tính. */
    SCHEMA,
    /** Có cả nội dung của tài liệu, của đỉnh và cạnh. */
    DATA
}
```

- **Dòng 47.** `SCHEMA,`: Tên loại, tên thuộc tính, câu hỏi. Không có dữ liệu thật.
- **Dòng 49.** `DATA`: Có tên người, số tiền, nội dung tài liệu. Quản trị viên phải cho phép riêng cho từng mô hình.

### `AiGateway.Turn`

Một lượt hỏi đáp đã qua.

```java 53
public record Turn(String question, String answer) {}
```

### `AiGateway.Request`

- `instructions`: lời dặn, nói mô hình phải làm gì
- `earlier`: những lượt hỏi đáp trước đó
- `question`: điều cần trả lời lần này

```java 60
public record Request(ModelPurpose purpose, Sends sends, String instructions, List<Turn> earlier, String question) {
```

### `AiGateway.Request (tạo)`

*Ai gọi: [`QueryWriter.prepare`](viet-cau.md#querywriterprepare), [`SchemaSuggester.suggest`](rut-trich.md#schemasuggestersuggest), [`TextExtractor.request`](rut-trich.md#textextractorrequest). Kiểm thử gọi thẳng: `AiGatewayTest`.*

```java 61
public Request(ModelPurpose purpose, Sends sends, String instructions, String question) {
    this(purpose, sends, instructions, List.of(), question);
}
```

- **Dòng 62.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `AiGateway.Request.messages`

*Ai gọi: [`AiGateway.write`](#aigatewaywrite), [`AiGateway.fill`](#aigatewayfill).*

```java 65
private List<Message> messages(String more) {
    List<Message> messages = new ArrayList<>();
    messages.add(new SystemMessage(instructions + more));
    for (Turn turn : earlier) {
        messages.add(new UserMessage(turn.question()));
        messages.add(new AssistantMessage(turn.answer()));
    }
    messages.add(new UserMessage(question));
    return messages;
}
```

- **Dòng 67.** `messages.add(new SystemMessage(instructions + more));`: Ba vai trong một cuộc trò chuyện với mô hình: *system* là lời dặn, *user* là người hỏi, *assistant* là câu trả lời cũ.
- **Dòng 68.** `for (kiểu x : danh sách)`: đi qua từng phần tử.

### `AiGateway.Trial`

Kết quả gọi thử.

- `dimensions`: số chiều của vector, null nếu là mô hình viết chữ

```java 82
public record Trial(long durationMs, Integer dimensions) {}
```

### `AiGateway (tạo)`

- `concurrent`: số yêu cầu gửi cùng lúc tới mọi dịch vụ AI

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 89
AiGateway(ModelSettings settings, ModelFactory clients, @Value("${graph.ai.concurrent:8}") int concurrent) {
    this.settings = settings;
    this.clients = clients;
    this.slots = new Semaphore(concurrent, true);
}
```

- **Dòng 89.** [`@Value`](../annotation.md#value) trên `concurrent`: Lấy cài đặt `graph.ai.concurrent`, không đặt thì lấy `8`.
- **Dòng 92.** `new Semaphore(concurrent, true)`: Có 8 "thẻ", ai muốn gọi mô hình phải cầm một thẻ. `true` là xếp hàng công bằng, ai tới trước được trước.

### `AiGateway.obstacle`

Vì sao chưa làm được việc này, hoặc rỗng nếu làm được.

Trả về **lý do** thay vì `false`, để giao diện nói được cho người dùng biết vì sao nút bị mờ.

*Ai gọi: [`QueryWriter.prepare`](viet-cau.md#querywriterprepare), [`AskController.config`](viet-cau.md#askcontrollerconfig), [`DocumentSearch.search`](tai-lieu.md#documentsearchsearch), [`DocumentService.add`](tai-lieu.md#documentserviceadd), [`DocumentService.embed`](tai-lieu.md#documentserviceembed), [`AiGateway.allowed`](#aigatewayallowed) và 1 chỗ khác.*

```java 96
public Optional<String> obstacle(ModelPurpose modelPurpose, Sends sends) {
    Optional<ModelSetting> setting = settings.find(modelPurpose);
    if (setting.isEmpty()) {
        return Optional.of("Quản trị viên chưa bật mô hình AI để " + modelPurpose.title());
    }
    if (sends == Sends.DATA && !setting.get().shareData()) {
        return Optional.of("Quản trị viên chưa cho gửi nội dung tài liệu và đồ thị tới mô hình '"
                + setting.get().model() + "'");
    }
    return Optional.empty();
}
```

- **Dòng 97.** [`ModelSettings.find`](#modelsettingsfind): Mô hình sẽ làm việc này, hoặc rỗng nếu chưa có hay chưa bật.
- **Dòng 105.** `empty` của `Optional`: "không có gì", thay cho null.

### `AiGateway.check`

Báo lỗi nếu chưa làm được việc này.

*Ai gọi: [`AnswerService.question`](tra-loi.md#answerservicequestion), [`AskController.stream`](viet-cau.md#askcontrollerstream), [`ExtractionService.read`](rut-trich.md#extractionserviceread), [`ExtractionService.resume`](rut-trich.md#extractionserviceresume), [`ProposalController.suggest`](rut-trich.md#proposalcontrollersuggest).*

```java 109
public void check(ModelPurpose modelPurpose, Sends sends) {
    allowed(modelPurpose, sends);
}
```

### `AiGateway.name`

Tên mô hình sẽ làm việc này, hoặc rỗng nếu chưa bật. Với việc tìm theo nghĩa thì tên này cũng cho biết vector là của ai.

*Ai gọi: [`AskController.config`](viet-cau.md#askcontrollerconfig), [`DocumentSearch.search`](tai-lieu.md#documentsearchsearch), [`DocumentService.list`](tai-lieu.md#documentservicelist), [`DocumentService.embed`](tai-lieu.md#documentserviceembed), [`DocumentTask.embed`](tai-lieu.md#documenttaskembed), [`AiStatusController.ready`](#aistatuscontrollerready). Kiểm thử gọi thẳng: `AiGatewayTest`.*

```java 117
public Optional<String> name(ModelPurpose modelPurpose) {
    return settings.find(modelPurpose).map(ModelSetting::model);
}
```

### `AiGateway.room`

Nên đưa nhiều nhất bao nhiêu ký tự dữ liệu trong một câu hỏi.

*Ai gọi: [`AnswerService.answer`](tra-loi.md#answerserviceanswer).*

```java 122
public int room(ModelPurpose modelPurpose) {
    return settings.find(modelPurpose)
            .map(setting -> setting.provider().room())
            .orElse(0);
}
```

- **Dòng 124.** [`Provider.room`](#providerroom): Nên đưa nhiều nhất bao nhiêu ký tự dữ liệu trong một câu hỏi.

### `AiGateway.write`

Hỏi mô hình và nhận về chữ.

- `onText`: nhận từng phần câu trả lời ngay khi mô hình viết ra; ném lỗi ở đây thì dừng, mô hình cũng thôi viết

*Ai gọi: [`AnswerService.answer`](tra-loi.md#answerserviceanswer), [`QueryWriter.write`](viet-cau.md#querywriterwrite). Kiểm thử gọi thẳng: `AiGatewayTest`.*

```java 133
public String write(Request request, Consumer<String> onText) {
    return send(allowed(request.purpose(), request.sends()), request.messages(""), null, onText);
}
```

### `AiGateway.fill`

Hỏi mô hình và nhận về một mẫu đã điền đủ các ô.

*Ai gọi: [`AnswerService.plan`](tra-loi.md#answerserviceplan), [`SchemaSuggester.suggest`](rut-trich.md#schemasuggestersuggest), [`TextExtractor.read`](rut-trich.md#textextractorread). Kiểm thử gọi thẳng: `AiGatewayTest`.*

```java 138
public <T> T fill(Request request, Class<T> form) {
    ModelSetting setting = allowed(request.purpose(), request.sends());
    BeanOutputConverter<T> converter = new BeanOutputConverter<>(form, JSON);
    // Dịch vụ nào không biết bắt mô hình viết đúng mẫu thì vẫn còn lời dặn này.
    List<Message> messages = request.messages("\n\n" + converter.getFormat());
    for (int i = 1; ; i++) {
        String text = send(setting, messages, converter.getJsonSchema(), _ -> {});
        try {
            T filled = converter.convert(text);
            if (filled != null) {
                return filled;
            }
        } catch (JacksonException e) {
            // Mô hình nhỏ thỉnh thoảng viết thừa một dấu, hỏi lại lần nữa thường là được.
        }
        if (i == TRIES) {
            throw unreachable(
                    "Mô hình '%s' trả lời không đúng mẫu, hãy thử lại hoặc chọn mô hình khác", setting.model());
        }
    }
}
```

- **Dòng 140.** `new BeanOutputConverter<>(form, JSON)`: Spring AI đổi một `record` Java thành JSON Schema, rồi đọc câu trả lời ngược về `record`.
- **Dòng 142.** Dặn bằng lời thêm một lần, cho dịch vụ không hỗ trợ bắt đúng mẫu.
- **Dòng 143.** `for (int i = 1; ; i++) {`: Vòng lặp không điều kiện dừng, vì chỗ dừng nằm bên trong: được thì `return`, hết lượt thì `throw`.
- **Dòng 154.** [`DomainException.unreachable`](../shared/chung.md#domainexceptionunreachable): Một máy chủ khác mà mình cần đang không trả lời.

### `AiGateway.embedQuestion`

Vector của một câu hỏi, để so với vector của các đoạn tài liệu.

*Ai gọi: [`DocumentSearch.search`](tai-lieu.md#documentsearchsearch).*

```java 161
public float[] embedQuestion(String question) {
    ModelSetting setting = allowed(ModelPurpose.EMBEDDING, Sends.DATA);
    return embed(setting, List.of(asQuestion(setting.model(), question))).getFirst();
}
```

- **Dòng 163.** `getFirst` của `List`: phần tử đầu. [`AiGateway.asQuestion`](#aigatewayasquestion): Qwen3 được huấn luyện để đọc câu hỏi kèm lời chỉ dẫn bằng tiếng Anh, còn đoạn tài liệu thì để nguyên.

### `AiGateway.asQuestion`

Qwen3 được huấn luyện để đọc câu hỏi kèm lời chỉ dẫn bằng tiếng Anh, còn đoạn tài liệu thì để nguyên.

*Ai gọi: [`AiGateway.embedQuestion`](#aigatewayembedquestion).*

```java 167
static String asQuestion(String model, String question) {
    boolean qwen = model.toLowerCase(Locale.ROOT).contains("qwen3-embedding");
    return qwen
            ? "Instruct: Given a web search query, retrieve relevant passages that answer the query\nQuery:"
                    + question
            : question;
}
```

- **Dòng 168.** `model.toLowerCase(Locale.ROOT).contains("qwen3-embedding")`: `Locale.ROOT` để chữ thường ra giống nhau ở mọi máy. Máy đặt tiếng Thổ Nhĩ Kỳ đổi `I` thành `ı`.

### `AiGateway.embed`

Đổi từng đoạn chữ thành một vector có độ dài bằng 1, theo đúng thứ tự gửi vào.

*Ai gọi: [`DocumentTask.embed`](tai-lieu.md#documenttaskembed). Kiểm thử gọi thẳng: `AiGatewayTest`.*

```java 176
public List<float[]> embed(List<String> texts) {
    return embed(allowed(ModelPurpose.EMBEDDING, Sends.DATA), texts);
}
```

### `AiGateway.trial`

Gọi thử một cấu hình, kể cả khi chưa bật: chỉ gửi đi một câu viết sẵn, không có dữ liệu nào của người dùng.

Nút **Gọi thử** ở trang cài đặt. Chỉ gửi một câu viết sẵn, không có dữ liệu nào của người dùng.

*Ai gọi: [`AiSettingController.test`](#aisettingcontrollertest).*

```java 181
public Trial trial(ModelSetting draft) {
    long start = System.nanoTime();
    Integer dimensions = null;
    if (draft.purpose() == ModelPurpose.EMBEDDING) {
        dimensions = embed(draft, List.of("xin chào")).getFirst().length;
    } else {
        send(draft, List.of(new UserMessage("Hãy trả lời đúng một từ: OK")), null, _ -> {});
    }
    return new Trial(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start), dimensions);
}
```

- **Dòng 182.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.

### `AiGateway.allowed`

Mọi hàm gửi dữ liệu đều đi qua đây, trừ [`AiGateway.trial`](#aigatewaytrial).

*Ai gọi: [`AiGateway.check`](#aigatewaycheck), [`AiGateway.write`](#aigatewaywrite), [`AiGateway.fill`](#aigatewayfill), [`AiGateway.embedQuestion`](#aigatewayembedquestion), [`AiGateway.embed`](#aigatewayembed).*

```java 192
private ModelSetting allowed(ModelPurpose modelPurpose, Sends sends) {
    obstacle(modelPurpose, sends).ifPresent(reason -> {
        throw conflict("%s", reason);
    });
    return settings.find(modelPurpose).orElseThrow();
}
```

- **Dòng 193.** [`AiGateway.obstacle`](#aigatewayobstacle): Vì sao chưa làm được việc này, hoặc rỗng nếu làm được. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.

### `AiGateway.send`

*Ai gọi: [`AiGateway.write`](#aigatewaywrite), [`AiGateway.fill`](#aigatewayfill), [`AiGateway.trial`](#aigatewaytrial).*

```java 199
private String send(ModelSetting setting, List<Message> messages, String schema, Consumer<String> onText) {
    return inTurn(() -> {
        if (!clients.simpleOnly(setting)) {
            try {
                return read(setting, new Prompt(messages, clients.options(setting, schema, false)), onText);
            } catch (RuntimeException e) {
                if (!ModelErrors.unsupported(e)) {
                    throw ModelErrors.explain(e, setting);
                }
            }
        }
        try {
            String text = read(setting, new Prompt(messages, clients.options(setting, schema, true)), onText);
            clients.rememberSimpleOnly(setting);
            return text;
        } catch (RuntimeException e) {
            throw ModelErrors.explain(e, setting);
        }
    });
}
```

- **Dòng 201.** `if (!clients.simpleOnly(setting)) {`: Lần đầu thử với đủ tùy chọn. Dịch vụ không hiểu thì gọi lại kiểu đơn giản, được thì nhớ để lần sau khỏi thử.
- **Dòng 205.** `if (!ModelErrors.unsupported(e)) {`: Chỉ thử lại khi lỗi là "không hiểu yêu cầu". Sai khóa hay mất mạng thì thử lại vô ích.

### `AiGateway.read`

*Ai gọi: [`AiGateway.send`](#aigatewaysend).*

```java 220
private String read(ModelSetting setting, Prompt prompt, Consumer<String> onText) {
    StringBuilder all = new StringBuilder();
    ReasoningFilter reasoningFilter = new ReasoningFilter();
    FinishReasonCategory finish = FinishReasonCategory.UNSPECIFIED;
    // Ra khỏi khối này là đóng luồng dữ liệu, nên khi người dùng bỏ đi giữa chừng thì mô hình cũng thôi viết.
    try (Stream<ChatResponse> parts = clients.chat(setting).stream(prompt).toStream()) {
        for (ChatResponse part : (Iterable<ChatResponse>) parts::iterator) {
            Generation result = part.getResult();
            if (result == null) {
                continue;
            }
            FinishReasonCategory reason = result.getMetadata().getFinishReasonCategory();
            if (reason != FinishReasonCategory.UNSPECIFIED) {
                finish = reason;
            }
            String text = reasoningFilter.pass(result.getOutput().getText());
            if (text.isEmpty()) {
                continue;
            }
            all.append(text);
            onText.accept(text);
        }
    }
    switch (finish) {
        case TRUNCATED -> throw unreachable("Mô hình '%s' dừng giữa chừng vì câu trả lời quá dài", setting.model());
        case FILTERED -> throw unreachable("Dịch vụ AI từ chối trả lời câu này theo chính sách nội dung của họ");
        // Dịch vụ theo kiểu OpenAI viết lý do dừng mỗi nơi một kiểu, còn của Anthropic thì lý do lạ nghĩa là câu
        // trả lời hỏng.
        case OTHER -> {
            if (setting.provider() == Provider.ANTHROPIC) {
                throw unreachable("Mô hình '%s' dừng bất thường, hãy thử lại", setting.model());
            }
        }
        default -> {}
    }
    if (all.toString().isBlank()) {
        throw unreachable("Mô hình '%s' không trả lời gì, hãy thử lại", setting.model());
    }
    return all.toString().strip();
}
```

- **Dòng 225.** `clients.chat(setting).stream(prompt).toStream()`: Đổi từ kiểu phản ứng (`Flux`) sang `Stream` thường. Luồng ảo cứ việc ngồi chờ, code đọc từ trên xuống.
- **Dòng 226.** `(Iterable<ChatResponse>) parts::iterator`: Mẹo để dùng vòng `for` với một `Stream`, vì cần ném lỗi giữa chừng.
- **Dòng 229.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 235.** Bỏ phần suy nghĩ, chỉ giữ câu trả lời.
- **Dòng 239.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.
- **Dòng 243.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 244.** `case TRUNCATED -> throw`: Câu trả lời cụt thì thà báo lỗi còn hơn để người dùng tưởng đã đủ.

### `AiGateway.embed (2)`

*Ai gọi: [`AiGateway.embedQuestion`](#aigatewayembedquestion), [`AiGateway.embed`](#aigatewayembed), [`AiGateway.trial`](#aigatewaytrial).*

```java 261
private List<float[]> embed(ModelSetting setting, List<String> texts) {
    return inTurn(() -> {
        List<Embedding> results;
        try {
            results = clients.embedding(setting)
                    .call(clients.embeddingRequest(setting, texts))
                    .getResults();
        } catch (RuntimeException e) {
            throw ModelErrors.explain(e, setting);
        }
        List<float[]> vectors = results.stream()
                .sorted(Comparator.comparing(Embedding::getIndex))
                .map(result -> unit(result.getOutput()))
                .toList();
        boolean usable = vectors.size() == texts.size()
                && vectors.stream()
                        .allMatch(vector -> vector.length > 0
                                && vector.length <= LONGEST_VECTOR
                                && vector.length == vectors.getFirst().length);
        if (!usable) {
            throw unreachable(
                    "Mô hình '%s' trả về vector không dùng được, hãy kiểm tra xem "
                            + "đây có phải mô hình tạo vector không",
                    setting.model());
        }
        return vectors;
    });
}
```

- **Dòng 272.** `sorted(Comparator.comparing(Embedding::getIndex))`: Dịch vụ không hứa trả về đúng thứ tự gửi đi. `sorted` của `Stream`: sắp thứ tự. `comparing` của `Comparator`: sắp theo một giá trị của phần tử.
- **Dòng 277.** `allMatch` của `Stream`: có phải tất cả đều thỏa không.
- **Dòng 279.** `vector.length == vectors.getFirst().length`: Mọi vector phải cùng số chiều, nếu không thì chắc chắn chọn nhầm loại mô hình.

### `AiGateway.unit`

*Ai gọi: [`AiGateway.embed`](#aigatewayembed-2).*

```java 290
private static float[] unit(float[] vector) {
    double sum = 0;
    for (float value : vector) {
        sum += (double) value * value;
    }
    double length = Math.sqrt(sum);
    if (length == 0 || !Double.isFinite(length)) {
        return new float[0];
    }
    float[] unit = new float[vector.length];
    for (int i = 0; i < vector.length; i++) {
        unit[i] = (float) (vector[i] / length);
    }
    return unit;
}
```

- **Dòng 295.** `sqrt` của `Math`: căn bậc hai.
- **Dòng 297.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 301.** `unit[i] = (float) (vector[i] / length)`: Chia cho độ dài để vector dài đúng 1. Sau đó so hai vector chỉ cần nhân và cộng.

### `AiGateway.inTurn`

*Ai gọi: [`AiGateway.send`](#aigatewaysend), [`AiGateway.embed`](#aigatewayembed-2).*

```java 306
private <T> T inTurn(Supplier<T> work) {
    try {
        if (!slots.tryAcquire(PATIENCE, TimeUnit.SECONDS)) {
            throw busy("Đang có quá nhiều yêu cầu tới mô hình AI, hãy thử lại sau ít phút");
        }
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException("Bị dừng khi đang chờ tới lượt", e);
    }
    try {
        return work.get();
    } finally {
        slots.release();
    }
}
```

- **Dòng 308.** `slots.tryAcquire(PATIENCE, TimeUnit.SECONDS)`: Đợi nhiều nhất 20 giây. Xếp hàng vô hạn thì máy chủ đầy những yêu cầu đang đợi.
- **Dòng 312.** `Thread.currentThread().interrupt();`: Bắt được `InterruptedException` thì phải bật lại cờ, để nơi gọi bên ngoài vẫn biết là đã bị yêu cầu dừng. `interrupt` của `Thread`: bảo một luồng dừng lại. Nó chỉ dừng ở chỗ nào có hỏi. `currentThread` của `Thread`: luồng đang chạy đoạn mã này.
- **Dòng 317.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 318.** `slots.release();`: Trong `finally`. Quên trả thẻ là sau 8 lần lỗi không ai gọi được nữa. `release` của `Semaphore`: trả lại một chỗ.

### `AiGateway.settings`

```java 84
private final ModelSettings settings;
```

### `AiGateway.clients`

```java 85
private final ModelFactory clients;
```

### `AiGateway.slots`

```java 86
private final Semaphore slots;
```

## `ModelErrors.java`

*Lớp, 96 dòng, `ai/gateway/integration/ModelErrors.java`.*

Đổi lỗi của dịch vụ AI thành câu người dùng hiểu được.

Người dùng không cần thấy `401 invalid x-api-key`. Lớp này đổi thành câu nói rõ **ai phải làm gì**.

**Mượn từ thư viện**

- Lỗi từ dịch vụ Claude: `AnthropicException` (mọi lỗi của thư viện Claude), `AnthropicIoException` (không nối được tới dịch vụ), `AnthropicServiceException` (dịch vụ trả lời bằng một mã lỗi).
- Lỗi từ dịch vụ kiểu OpenAI: `OpenAIException` (mọi lỗi của thư viện OpenAI), `OpenAIIoException` (không nối được tới dịch vụ), `OpenAIServiceException` (dịch vụ trả lời bằng một mã lỗi).
- Đọc ghi dòng byte: `InterruptedIOException` (đang đọc ghi thì bị yêu cầu dừng).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`ModelSetting`](#modelsettingjava).

### Khai báo

```java 18
final class ModelErrors {
    private static final int LONGEST = 300;
    /** Mỗi dịch vụ báo việc này bằng một câu khác nhau. */
    private static final Pattern TOO_LONG = Pattern.compile(
            "(?i)context (length|window|size)|(prompt|input) is too (long|large)|maximum context|too many tokens");

    private ModelErrors() {}
```

- **Dòng 21.** `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.

### `ModelErrors.unsupported`

Lỗi có thể do dịch vụ này không hiểu những tùy chọn thêm, như bắt mô hình viết đúng mẫu.

*Ai gọi: [`AiGateway.send`](#aigatewaysend).*

```java 27
static boolean unsupported(RuntimeException error) {
    int status = causes(error)
            .mapToInt(ModelErrors::status)
            .filter(code -> code > 0)
            .findFirst()
            .orElse(0);
    return status == 400 || status == 422 || status == 501;
}
```

- **Dòng 29.** `mapToInt` của `Stream`: đổi từng phần tử thành số nguyên.
- **Dòng 33.** `status == 400 || status == 422 || status == 501`: Ba mã mà dịch vụ dùng để nói "tôi không hiểu tùy chọn này".

### `ModelErrors.explain`

*Ai gọi: [`AiGateway.send`](#aigatewaysend), [`AiGateway.embed`](#aigatewayembed-2).*

```java 36
static RuntimeException explain(RuntimeException error, ModelSetting setting) {
    for (Throwable cause : causes(error).toList()) {
        int status = status(cause);
        if (status > 0) {
            return refused(status, cause.getMessage(), setting);
        }
        if (cause instanceof OpenAIIoException || cause instanceof AnthropicIoException) {
            boolean late = causes(cause).anyMatch(InterruptedIOException.class::isInstance);
            return late
                    ? unreachable("Mô hình '%s' trả lời quá lâu nên đã dừng chờ", setting.model())
                    : unreachable("Không nối được tới dịch vụ AI ở %s", setting.baseUrl());
        }
        if (cause instanceof OpenAIException || cause instanceof AnthropicException) {
            return unreachable(
                    "Không hiểu câu trả lời của dịch vụ AI ở %s, hãy kiểm tra lại địa chỉ", setting.baseUrl());
        }
    }
    return error;
}
```

- **Dòng 40.** [`ModelErrors.refused`](#modelerrorsrefused): Mã 401 và 403 không được trả nguyên ra ngoài: giao diện sẽ tưởng chính người dùng bị hết phiên.
- **Dòng 43.** Phân biệt "chờ lâu quá" với "không nối được", vì cách sửa khác nhau. `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. `isInstance` của `Class`: đối tượng có thuộc kiểu này không.
- **Dòng 45.** [`DomainException.unreachable`](../shared/chung.md#domainexceptionunreachable): Một máy chủ khác mà mình cần đang không trả lời.

### `ModelErrors.refused`

Mã 401 và 403 không được trả nguyên ra ngoài: giao diện sẽ tưởng chính người dùng bị hết phiên.

*Ai gọi: [`ModelErrors.explain`](#modelerrorsexplain).*

```java 57
private static RuntimeException refused(int status, String message, ModelSetting setting) {
    return switch (status) {
        // Không kèm lời của dịch vụ, vì trong đó có thể có một phần của khóa.
        case 401, 403 -> unreachable("Dịch vụ AI không nhận khóa, quản trị viên cần kiểm tra lại khóa");
        case 404 ->
            unreachable(
                    "Dịch vụ AI ở %s không có mô hình '%s', hoặc địa chỉ chưa đúng",
                    setting.baseUrl(), setting.model());
        case 429 -> busy("Dịch vụ AI đang nhận quá nhiều yêu cầu hoặc đã hết hạn mức, hãy thử lại sau");
        case 400, 413, 422 ->
            TOO_LONG.matcher(String.valueOf(message)).find()
                    ? unreachable(
                            "Câu hỏi cùng dữ liệu kèm theo dài quá sức đọc của mô hình '%s'. Hãy hỏi "
                                    + "hẹp hơn, hoặc nhờ quản trị viên chọn mô hình đọc được nhiều hơn",
                            setting.model())
                    : unreachable("Dịch vụ AI từ chối yêu cầu: %s", shorten(message));
        default -> unreachable("Dịch vụ AI đang gặp lỗi (mã %d), hãy thử lại sau", status);
    };
}
```

- **Dòng 60.** `case 401, 403 -> unreachable(`: Đổi thành 502. Trả nguyên 401 thì giao diện tưởng người dùng hết phiên và đá họ ra trang đăng nhập.
- **Dòng 67.** `TOO_LONG.matcher(String.valueOf(message)).find()`: Không có mã lỗi riêng cho "dài quá", nên phải nhìn chữ. `find` của `Matcher`: tìm chỗ khớp kế tiếp. `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.

### `ModelErrors.shorten`

*Ai gọi: [`ModelErrors.refused`](#modelerrorsrefused).*

```java 77
private static String shorten(String message) {
    String text = String.valueOf(message)
            .replaceFirst("^\\d{3}: ", "")
            .replaceAll("\\s+", " ")
            .strip();
    return text.length() <= LONGEST ? text : text.substring(0, LONGEST) + "…";
}
```

### `ModelErrors.status`

*Ai gọi: [`ModelErrors.unsupported`](#modelerrorsunsupported), [`ModelErrors.explain`](#modelerrorsexplain).*

```java 85
private static int status(Throwable error) {
    return switch (error) {
        case OpenAIServiceException e -> e.statusCode();
        case AnthropicServiceException e -> e.statusCode();
        default -> 0;
    };
}
```

- **Dòng 87.** `case OpenAIServiceException e -> e.statusCode();`: `switch` theo **kiểu** của đối tượng, có từ Java 21.

### `ModelErrors.causes`

*Ai gọi: [`ModelErrors.unsupported`](#modelerrorsunsupported), [`ModelErrors.explain`](#modelerrorsexplain).*

```java 93
private static Stream<Throwable> causes(Throwable error) {
    return Stream.iterate(error, cause -> cause != null, Throwable::getCause);
}
```

- **Dòng 94.** Đi lần theo chuỗi nguyên nhân cho tới hết.

## `ModelFactory.java`

*Cấu hình Spring, 175 dòng, `ai/gateway/integration/ModelFactory.java`.*

Tạo đối tượng Spring AI cho từng mô hình. Cấu hình nằm trong cơ sở dữ liệu và đổi được lúc đang chạy, nên không dùng cách khai báo sẵn trong application.properties của Spring AI.

Spring AI thường đọc cấu hình từ `application.properties` lúc khởi động. Ở đây quản trị viên đổi mô hình trên màn hình, nên phải tự tạo đối tượng khi cần.

**Mượn từ thư viện**

- Yêu cầu gửi cho Claude: `OutputConfig` (lựa chọn về cách mô hình trả lời).
- Đo đạc: `MeterRegistry` (nơi gom mọi số đo của ứng dụng), `ObservationRegistry` (nơi nhận thông báo "việc này bắt đầu, kết thúc").
- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Nhiều luồng cùng chạy: `ConcurrentHashMap` (bảng tra nhiều luồng dùng chung an toàn).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Gọi mô hình AI (Spring AI): `AnthropicCacheOptions` (lựa chọn nhớ đệm phần đầu câu hỏi), `AnthropicCacheStrategy` (nhớ đệm phần nào), `AnthropicChatModel` (nói chuyện với Claude), `AnthropicChatOptions` (lựa chọn khi gọi Claude), `ChatModel` (mô hình trò chuyện, của hãng nào cũng được), `ChatModelMeterObservationHandler` (đếm số chữ đã dùng), `ChatOptions` (lựa chọn chung khi hỏi), `EmbeddingModel` (mô hình đổi chữ thành vector), `EmbeddingRequest` (yêu cầu đổi), `EmbeddingModelMeterObservationHandler` (đếm số chữ đã dùng), `OpenAiChatModel` (nói chuyện với dịch vụ kiểu OpenAI, gồm cả Ollama), `OpenAiChatOptions` (lựa chọn khi gọi), `OpenAiEmbeddingModel` (đổi chữ thành vector), `OpenAiEmbeddingOptions` (lựa chọn khi đổi).

**Dùng của dự án:** [`ModelSettings`](#modelsettingsjava), [`ModelSetting`](#modelsettingjava), [`Provider`](#providerjava).

### Khai báo

```java 37
@Configuration
class ModelFactory {
    private static final int RETRIES = 2;
    /** API của Anthropic bắt buộc nói trước độ dài tối đa của câu trả lời, tính bằng token và gồm cả phần suy nghĩ. */
    private static final int LONGEST_ANSWER = 16_000;

    private final ModelSettings settings;
    private final ObservationRegistry observations;
    private final Duration timeout;
    private final Map<ModelSetting, ChatModel> chats = new ConcurrentHashMap<>();
    private final Map<ModelSetting, EmbeddingModel> embeddings = new ConcurrentHashMap<>();
    /** Những dịch vụ chỉ hiểu yêu cầu đơn giản nhất. */
    private final Set<ModelSetting> simpleOnly = ConcurrentHashMap.newKeySet();
```

- **Dòng 37.** [`@Configuration`](../annotation.md#configuration) Lớp chứa công thức tạo bean.
- **Dòng 43.** `settings`: [`ModelSettings`](#modelsettingsjava). Mô hình nào dùng cho việc gì.
- **Dòng 44.** `observations`: nơi nhận thông báo "việc này bắt đầu, kết thúc".
- **Dòng 45.** `timeout`: một khoảng thời gian.
- **Dòng 46.** Khóa là cả dòng cấu hình. `record` so bằng nội dung, nên đổi bất cứ ô nào cũng thành khóa mới.

### `ModelFactory (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 51
ModelFactory(
        ModelSettings settings,
        ObservationRegistry observations,
        @Value("${graph.ai.timeout:5m}") Duration timeout) {
    this.settings = settings;
    this.observations = observations;
    this.timeout = timeout;
}
```

- **Dòng 54.** [`@Value`](../annotation.md#value) trên `timeout`: Lấy cài đặt `graph.ai.timeout`, không đặt thì lấy `5m`.

### `ModelFactory.chatTokens`

Đếm token đã dùng, xem được ở /actuator/prometheus.

Spring AI phát ra số token đã dùng cho mỗi lần gọi. Bean này đổi chúng thành số đo để Prometheus lấy.

*Ai gọi: Spring, lúc khởi động.*

```java 61
@Bean
static ChatModelMeterObservationHandler chatTokens(MeterRegistry meters) {
    return new ChatModelMeterObservationHandler(meters);
}
```

- **Dòng 61.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

### `ModelFactory.embeddingTokens`

*Ai gọi: Spring, lúc khởi động.*

```java 66
@Bean
static EmbeddingModelMeterObservationHandler embeddingTokens(MeterRegistry meters) {
    return new EmbeddingModelMeterObservationHandler(meters);
}
```

- **Dòng 66.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

### `ModelFactory.chat`

*Ai gọi: [`AiGateway.read`](#aigatewayread).*

```java 71
ChatModel chat(ModelSetting setting) {
    return kept(
            chats,
            setting,
            _ -> setting.provider() == Provider.ANTHROPIC
                    ? AnthropicChatModel.builder()
                            .options((AnthropicChatOptions) options(setting, null, true))
                            .observationRegistry(observations)
                            .build()
                    : OpenAiChatModel.builder()
                            .options((OpenAiChatOptions) options(setting, null, true))
                            .observationRegistry(observations)
                            .build());
}
```

- **Dòng 72.** [`ModelFactory.kept`](#modelfactorykept): Mỗi đối tượng có sẵn các kết nối nên dùng đi dùng lại.

### `ModelFactory.embedding`

*Ai gọi: [`AiGateway.embed`](#aigatewayembed-2).*

```java 86
EmbeddingModel embedding(ModelSetting setting) {
    return kept(
            embeddings,
            setting,
            _ -> OpenAiEmbeddingModel.builder()
                    .options(embeddingOptions(setting))
                    .observationRegistry(observations)
                    .build());
}
```

### `ModelFactory.embeddingRequest`

*Ai gọi: [`AiGateway.embed`](#aigatewayembed-2).*

```java 96
EmbeddingRequest embeddingRequest(ModelSetting setting, List<String> texts) {
    return new EmbeddingRequest(texts, embeddingOptions(setting));
}
```

### `ModelFactory.simpleOnly`

*Ai gọi: [`AiGateway.send`](#aigatewaysend).*

```java 100
boolean simpleOnly(ModelSetting setting) {
    return simpleOnly.contains(setting);
}
```

### `ModelFactory.rememberSimpleOnly`

*Ai gọi: [`AiGateway.send`](#aigatewaysend).*

```java 104
void rememberSimpleOnly(ModelSetting setting) {
    simpleOnly.add(setting);
}
```

### `ModelFactory.options`

- `schema`: mẫu JSON mà câu trả lời phải theo, null là trả lời tự do
- `simple`: bỏ mọi tùy chọn mà không phải dịch vụ nào cũng hiểu

*Ai gọi: [`AiGateway.send`](#aigatewaysend), [`ModelFactory.chat`](#modelfactorychat).*

```java 112
ChatOptions options(ModelSetting setting, String schema, boolean simple) {
    if (setting.provider() == Provider.ANTHROPIC) {
        AnthropicChatOptions.Builder options = AnthropicChatOptions.builder()
                .baseUrl(setting.baseUrl())
                .apiKey(settings.key(setting))
                .model(setting.model())
                .timeout(timeout)
                .maxRetries(RETRIES)
                .maxTokens(LONGEST_ANSWER);
        if (simple) {
            return options.build();
        }
        // Lời dặn và schema giống nhau giữa các câu hỏi, nên để dịch vụ nhớ lại cho rẻ và nhanh hơn.
        options.effort(OutputConfig.Effort.MEDIUM)
                .cacheOptions(AnthropicCacheOptions.builder()
                        .strategy(AnthropicCacheStrategy.SYSTEM_ONLY)
                        .build());
        if (schema != null) {
            options.outputSchema(schema);
        }
        return options.build();
    }
    OpenAiChatOptions.Builder options = OpenAiChatOptions.builder()
            .baseUrl(setting.baseUrl())
            .apiKey(settings.key(setting))
            .model(setting.model())
            .timeout(timeout)
            .maxRetries(RETRIES);
    // Mô hình nhỏ chạy trên máy mình viết ổn định hơn hẳn khi không để nó chọn ngẫu nhiên.
    if (setting.provider() == Provider.OLLAMA) {
        options.temperature(0.0);
    }
    if (simple) {
        return options.build();
    }
    // Mô hình chạy bằng CPU viết vài chữ mỗi giây, để nó suy nghĩ thành lời trước khi trả lời thì người hỏi phải
    // chờ nhiều phút.
    if (setting.provider() == Provider.OLLAMA) {
        options.reasoningEffort("none");
    }
    options.streamUsage(true);
    if (schema != null) {
        options.outputSchema(schema);
    }
    return options.build();
}
```

- **Dòng 116.** [`ModelSettings.key`](#modelsettingskey): Khóa dịch vụ, chữ trống nếu dịch vụ không cần khóa.
- **Dòng 121.** `if (simple) {`: Từ đây trở xuống là những tùy chọn không phải dịch vụ nào cũng hiểu.
- **Dòng 127.** `AnthropicCacheStrategy.SYSTEM_ONLY`: Lời dặn và schema dài mà lần nào cũng giống nhau. Nhờ dịch vụ nhớ lại phần đó (*prompt caching*).
- **Dòng 142.** `options.temperature(0.0)`: Nhiệt độ 0 là luôn chọn chữ có khả năng nhất, không ngẫu nhiên.
- **Dòng 150.** `options.reasoningEffort("none")`: Tắt phần suy nghĩ của mô hình chạy trên máy mình.

### `ModelFactory.embeddingOptions`

*Ai gọi: [`ModelFactory.embedding`](#modelfactoryembedding), [`ModelFactory.embeddingRequest`](#modelfactoryembeddingrequest).*

```java 159
private OpenAiEmbeddingOptions embeddingOptions(ModelSetting setting) {
    return OpenAiEmbeddingOptions.builder()
            .baseUrl(setting.baseUrl())
            .apiKey(settings.key(setting))
            .model(setting.model())
            .timeout(timeout)
            .maxRetries(RETRIES)
            .build();
}
```

### `ModelFactory.kept`

Mỗi đối tượng có sẵn các kết nối nên dùng đi dùng lại. Cấu hình đổi thì tạo cái mới, bỏ cái cũ.

*Ai gọi: [`ModelFactory.chat`](#modelfactorychat), [`ModelFactory.embedding`](#modelfactoryembedding).*

```java 170
private <T> T kept(Map<ModelSetting, T> all, ModelSetting setting, Function<ModelSetting, T> create) {
    all.keySet().removeIf(old -> old.purpose() == setting.purpose() && !old.equals(setting));
    simpleOnly.removeIf(old -> old.purpose() == setting.purpose() && !old.equals(setting));
    return all.computeIfAbsent(setting, create);
}
```

- **Dòng 171.** Bỏ đối tượng của cấu hình cũ, nếu không mỗi lần đổi khóa lại để lại một cái trong bộ nhớ. `removeIf` của `Collection`: bỏ mọi phần tử thỏa điều kiện.
- **Dòng 173.** `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.

## `ReasoningFilter.java`

*Lớp, 46 dòng, `ai/gateway/integration/ReasoningFilter.java`.*

Bỏ phần suy nghĩ mà vài mô hình viết ra trước câu trả lời, trong cặp `<think>` và `</think>`.

Chữ tới từng mẩu nhỏ, dấu `<think>` có thể bị cắt làm đôi: mẩu trước `<thi`, mẩu sau `nk>`. Vì vậy phải giữ lại một chút trước khi quyết định.

### Khai báo

```java 4
final class ReasoningFilter {
    private static final String OPEN = "<think>";
    private static final String CLOSE = "</think>";

    /** Những chữ đã nhận mà chưa biết là suy nghĩ hay câu trả lời. */
    private final StringBuilder held = new StringBuilder();

    private boolean thinking;
    private boolean passed;
```

### `ReasoningFilter.pass`

Nhận phần chữ tiếp theo, trả về phần thuộc về câu trả lời.

*Ai gọi: [`AiGateway.read`](#aigatewayread).*

```java 15
String pass(String text) {
    if (text == null) {
        return "";
    }
    if (passed) {
        return text;
    }
    held.append(text);
    if (!thinking) {
        String start = held.toString().stripLeading();
        // Mới có vài chữ đầu của "<think>" thì phải đợi thêm.
        if (start.length() < OPEN.length() && OPEN.startsWith(start)) {
            return "";
        }
        if (!start.startsWith(OPEN)) {
            passed = true;
            return start;
        }
        thinking = true;
    }
    int end = held.indexOf(CLOSE);
    if (end < 0) {
        // Chỉ cần giữ đoạn cuối, đủ để nhận ra dấu đóng bị cắt làm đôi.
        if (held.length() > CLOSE.length()) {
            held.delete(0, held.length() - CLOSE.length());
        }
        return "";
    }
    passed = true;
    return held.substring(end + CLOSE.length()).stripLeading();
}
```

- **Dòng 19.** `if (passed) {`: Đã qua phần suy nghĩ thì mọi chữ sau đi thẳng, không giữ lại gì.
- **Dòng 26.** Mới có `<th` thì chưa biết, đợi thêm.
- **Dòng 39.** `held.delete(0, held.length() - CLOSE.length())`: Phần suy nghĩ có thể rất dài, chỉ giữ đuôi đủ để nhận ra `</think>`.
