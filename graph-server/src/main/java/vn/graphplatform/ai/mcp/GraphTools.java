package vn.graphplatform.ai.mcp;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.forbidden;

import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import vn.graphplatform.ai.answer.application.GraphSearch;
import vn.graphplatform.ai.answer.domain.GraphText;
import vn.graphplatform.ai.ask.domain.SchemaText;
import vn.graphplatform.ai.document.application.DocumentSearch;
import vn.graphplatform.ai.extract.application.ExtractionService;
import vn.graphplatform.ai.extract.domain.ExtractionResult;
import vn.graphplatform.ai.extract.domain.ExtractionResult.Entity;
import vn.graphplatform.ai.extract.domain.ExtractionResult.Relation;
import vn.graphplatform.ai.extract.domain.ExtractionResult.Value;
import vn.graphplatform.ai.extract.domain.Proposal;
import vn.graphplatform.ai.gateway.application.AiOptions;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.model.Access;
import vn.graphplatform.auth.model.Access.Action;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.api.GraphQueries;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.web.api.Audit;
import vn.graphplatform.web.api.ErrorStatus;

/**
 * Những việc trợ lý AI bên ngoài làm được với đồ thị, qua giao thức MCP. Trợ lý có đúng quyền của chủ API token, và
 * không có việc nào ghi thẳng vào đồ thị: muốn thêm dữ liệu thì gửi đề xuất cho người duyệt.
 */
@Component
class GraphTools {
    private static final Logger LOG = LoggerFactory.getLogger(GraphTools.class);
    private static final int ROWS = 200;
    private static final int LONGEST = 40_000;
    private static final int PASSAGES = 20;

    private final GraphCatalog graphs;
    private final PermissionService permissions;
    private final SchemaCatalog schemas;
    private final GraphQueries queries;
    private final GraphSearch search;
    private final DocumentSearch documents;
    private final ExtractionService extraction;

    GraphTools(
            GraphCatalog graphs,
            PermissionService permissions,
            SchemaCatalog schemas,
            GraphQueries queries,
            GraphSearch search,
            DocumentSearch documents,
            ExtractionService extraction) {
        this.graphs = graphs;
        this.permissions = permissions;
        this.schemas = schemas;
        this.queries = queries;
        this.search = search;
        this.documents = documents;
        this.extraction = extraction;
    }

    /** Một đỉnh trợ lý muốn thêm. */
    record NewVertex(
            @McpToolParam(description = "Loại đỉnh, lấy trong schema")
            String label,

            @McpToolParam(description = "Tên gọi của đỉnh, các cạnh dùng tên này để chỉ tới nó")
            String name,

            @McpToolParam(description = "Tên và giá trị của từng thuộc tính", required = false)
            Map<String, Object> properties,

            @McpToolParam(description = "Câu làm căn cứ, để người duyệt đối chiếu", required = false)
            String quote) {
        private Entity entity() {
            return new Entity(label, name, values(properties), quote);
        }
    }

    /** Một cạnh trợ lý muốn thêm. */
    record NewEdge(
            @McpToolParam(description = "Loại cạnh, lấy trong schema")
            String label,

            @McpToolParam(description = "Tên của đỉnh đầu") String from,
            @McpToolParam(description = "Tên của đỉnh cuối") String to,

            @McpToolParam(description = "Tên và giá trị của từng thuộc tính", required = false)
            Map<String, Object> properties,

            @McpToolParam(description = "Câu làm căn cứ, để người duyệt đối chiếu", required = false)
            String quote) {
        private Relation relation() {
            return new Relation(label, from, to, values(properties), quote);
        }
    }

    private static List<Value> values(Map<String, Object> properties) {
        return properties == null
                ? List.of()
                : properties.entrySet().stream()
                        .filter(entry -> entry.getValue() != null)
                        .map(entry -> new Value(entry.getKey(), String.valueOf(entry.getValue())))
                        .toList();
    }

    @McpTool(
            name = "list_graphs",
            title = "Danh sách đồ thị",
            description = "Các đồ thị người dùng được xem. Mỗi đồ thị nằm trong một không "
                    + "gian, các công cụ khác cần cả hai tên.",
            annotations =
                    @McpAnnotations(
                            readOnlyHint = true,
                            destructiveHint = false,
                            idempotentHint = true,
                            openWorldHint = false))
    public CallToolResult listGraphs() {
        return answer("list_graphs", null, null, () -> {
            String all = graphs.all().stream()
                    .filter(graph -> permissions.on(graph.space(), graph.name()).any())
                    .map(graph -> "- space: " + graph.space() + ", graph: " + graph.name() + ", tên hiển thị: "
                            + graph.nickname())
                    .collect(Collectors.joining("\n"));
            return all.isEmpty() ? "Người dùng này chưa được xem đồ thị nào." : all;
        });
    }

    @McpTool(
            name = "describe_graph",
            title = "Schema của đồ thị",
            description = "Các loại đỉnh, loại cạnh, thuộc tính của một đồ thị, và cách viết câu Cypher ở đây. "
                    + "Gọi trước khi viết câu truy vấn.",
            annotations =
                    @McpAnnotations(
                            readOnlyHint = true,
                            destructiveHint = false,
                            idempotentHint = true,
                            openWorldHint = false))
    public CallToolResult describeGraph(
            @McpToolParam(description = "Tên không gian") String space,
            @McpToolParam(description = "Tên đồ thị") String graph) {
        return answer(
                "describe_graph",
                space,
                graph,
                () -> SchemaText.write(schemas.seen(open(space, graph, Access::any))) + "\n\n"
                        + AiOptions.text("cypher"));
    }

    @McpTool(
            name = "query_graph",
            title = "Chạy câu truy vấn",
            description =
                    "Chạy một câu Cypher hoặc Gremlin chỉ đọc và trả về bảng kết quả. Câu có ghi dữ liệu bị từ chối.",
            annotations =
                    @McpAnnotations(
                            readOnlyHint = true,
                            destructiveHint = false,
                            idempotentHint = true,
                            openWorldHint = false))
    public CallToolResult queryGraph(
            @McpToolParam(description = "Tên không gian") String space,
            @McpToolParam(description = "Tên đồ thị") String graph,
            @McpToolParam(description = "Câu truy vấn. Nên có LIMIT") String query,
            @McpToolParam(description = "cypher (mặc định) hoặc gremlin", required = false) String language) {
        return answer("query_graph", space, graph, () -> {
            boolean gremlin = "gremlin".equalsIgnoreCase(language);
            check(
                    gremlin || language == null || language.isBlank() || language.equalsIgnoreCase("cypher"),
                    "language phải là cypher hoặc gremlin");
            Graph target = open(space, graph, Access::execute);
            Map<String, Object> result =
                    queries.read(target, new Query(gremlin ? Language.GREMLIN : Language.CYPHER, query, null));
            return new GraphText(schemas.seen(target), ROWS, LONGEST).table((Map<?, ?>) result.get("table_view"))
                    + (Boolean.TRUE.equals(result.get("result_truncated"))
                            ? "\n(máy chủ chỉ trả về " + result.get("result_limit") + " dòng đầu)"
                            : "");
        });
    }

    @McpTool(
            name = "find_vertices",
            title = "Tìm theo tên",
            description = "Tìm những đỉnh có tên như vậy (gõ thiếu hoặc không dấu cũng được), rồi trả về phần đồ "
                    + "thị quanh chúng và đường nối giữa chúng.",
            annotations =
                    @McpAnnotations(
                            readOnlyHint = true,
                            destructiveHint = false,
                            idempotentHint = true,
                            openWorldHint = false))
    public CallToolResult findVertices(
            @McpToolParam(description = "Tên không gian") String space,
            @McpToolParam(description = "Tên đồ thị") String graph,
            @McpToolParam(description = "Các tên cần tìm, nhiều nhất 10") List<String> names) {
        return answer("find_vertices", space, graph, () -> {
            check(names != null && !names.isEmpty(), "Chưa có tên nào để tìm");
            GraphSearch.Part part = search.around(open(space, graph, Access::execute), names);
            String more = part.complete() ? "" : "\n(đồ thị lớn nên mới dò được một phần)";
            return part.starts().isEmpty() ? "Không tìm thấy đỉnh nào có tên như vậy." + more : part.text() + more;
        });
    }

    @McpTool(
            name = "search_documents",
            title = "Tìm trong tài liệu",
            description = "Tìm những đoạn tài liệu của đồ thị liên quan tới một câu hỏi.",
            annotations =
                    @McpAnnotations(
                            readOnlyHint = true,
                            destructiveHint = false,
                            idempotentHint = true,
                            openWorldHint = false))
    public CallToolResult searchDocuments(
            @McpToolParam(description = "Tên không gian") String space,
            @McpToolParam(description = "Tên đồ thị") String graph,
            @McpToolParam(description = "Điều cần tìm") String question,
            @McpToolParam(description = "Số đoạn, mặc định 6, nhiều nhất 20", required = false) Integer limit) {
        return answer("search_documents", space, graph, () -> {
            check(question != null && !question.isBlank(), "Chưa có câu hỏi");
            DocumentSearch.Result result = documents.search(
                    open(space, graph, Access::any), question, limit == null ? 6 : Math.clamp(limit, 1, PASSAGES));
            if (result.found().isEmpty()) {
                return "Không có đoạn nào liên quan.";
            }
            return result.found().stream()
                    .map(found -> "## " + found.document() + ", đoạn " + found.seq() + "\n" + found.content())
                    .collect(Collectors.joining("\n\n"));
        });
    }

    @McpTool(
            name = "propose_changes",
            title = "Đề xuất dữ liệu mới",
            description = "Gửi những đỉnh và cạnh muốn thêm cho người dùng duyệt. Chưa ghi gì vào đồ thị. Loại "
                    + "và thuộc tính phải có trong schema.",
            annotations = @McpAnnotations(readOnlyHint = false, destructiveHint = false, openWorldHint = false))
    public CallToolResult proposeChanges(
            @McpToolParam(description = "Tên không gian") String space,
            @McpToolParam(description = "Tên đồ thị") String graph,
            @McpToolParam(description = "Tên ngắn cho đề xuất này, để người duyệt nhận ra") String title,
            @McpToolParam(description = "Các đỉnh, kể cả đỉnh đã có mà cạnh mới nối tới") List<NewVertex> vertices,
            @McpToolParam(description = "Các cạnh nối những đỉnh trên", required = false) List<NewEdge> edges) {
        return answer("propose_changes", space, graph, () -> {
            Graph target = open(space, graph, access -> access.some(Action.WRITE));
            Proposal proposal = extraction.propose(
                    target,
                    title,
                    new ExtractionResult(
                            vertices.stream().map(NewVertex::entity).toList(),
                            edges == null
                                    ? List.of()
                                    : edges.stream().map(NewEdge::relation).toList()));
            return "Đã gửi đề xuất số " + proposal.id()
                    + ". Chưa có gì được ghi: người dùng cần mở trang Duyệt đề xuất để xem và nhận từng mục."
                    + (proposal.message() == null ? "" : "\n" + proposal.message());
        });
    }

    /** Không nói rõ là không có hay không được xem, để không ai dò được tên đồ thị của người khác. */
    private Graph open(String space, String graph, Predicate<Access> allowed) {
        Access access = space == null || graph == null ? Access.NONE : permissions.on(space, graph);
        if (!access.any()) {
            throw forbidden("Không có đồ thị này, hoặc người dùng không được xem. Gọi list_graphs "
                    + "để biết các đồ thị có thể dùng");
        }
        if (!allowed.test(access)) {
            throw forbidden("Người dùng không có quyền làm việc này trên đồ thị '%s'", graph);
        }
        return graphs.get(space, graph);
    }

    /** Lỗi cũng là một câu trả lời, để trợ lý đọc được mà sửa. Lỗi lạ thì chỉ ghi vào nhật ký của máy chủ. */
    private static CallToolResult answer(String tool, String space, String graph, Supplier<String> work) {
        int status = HttpStatus.OK.value();
        try {
            return CallToolResult.builder().addTextContent(work.get()).build();
        } catch (DomainException e) {
            status = ErrorStatus.of(e.code()).value();
            return CallToolResult.builder()
                    .addTextContent(e.getMessage())
                    .isError(true)
                    .build();
        } catch (RuntimeException e) {
            status = HttpStatus.INTERNAL_SERVER_ERROR.value();
            LOG.error("Lỗi khi trợ lý AI gọi {}", tool, e);
            return CallToolResult.builder()
                    .addTextContent("Máy chủ gặp lỗi")
                    .isError(true)
                    .build();
        } finally {
            RequestContextHolder.currentRequestAttributes()
                    .setAttribute(
                            Audit.DONE,
                            new Audit.Done("Trợ lý AI: " + tool, space, graph, status),
                            RequestAttributes.SCOPE_REQUEST);
        }
    }
}
