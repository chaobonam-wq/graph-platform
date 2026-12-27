package vn.graphplatform.ai.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import vn.graphplatform.ai.Company;
import vn.graphplatform.ai.document.application.DocumentService;
import vn.graphplatform.ai.gateway.application.AiOptions;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.support.People;
import vn.graphplatform.support.PortTest;
import vn.graphplatform.support.Visitor;

/** Dùng đúng thư viện MCP mà các trợ lý AI dùng để nối vào máy chủ đang chạy. */
@PortTest
class McpTest {
    private static final Map<String, Object> INITIALIZE = Map.of(
            "jsonrpc",
            "2.0",
            "id",
            1,
            "method",
            "initialize",
            "params",
            Map.of(
                    "protocolVersion",
                    "2025-06-18",
                    "capabilities",
                    Map.of(),
                    "clientInfo",
                    Map.of("name", "thử", "version", "1")));

    @LocalServerPort
    int port;

    @Autowired
    Company company;

    @Autowired
    AiOptions options;

    @Autowired
    DocumentService documents;

    @Autowired
    People people;

    @Autowired
    JdbcClient sql;

    private Graph graph;

    @BeforeEach
    void start() {
        options.mcp(true);
        graph = company.create();
    }

    @AfterEach
    void stop() {
        options.mcp(false);
    }

    private String token(String username) throws Exception {
        return Visitor.signIn(port, username).newToken().path("secret").asString();
    }

    private McpSyncClient connect(String token) {
        McpSyncClient client = McpClient.sync(HttpClientStreamableHttpTransport.builder("http://127.0.0.1:" + port)
                        .endpoint("/api/v1.3/mcp")
                        .addHttpRequestCustomizer(
                                (request, _, _, _, _) -> request.setHeader("Authorization", "Bearer " + token))
                        .build())
                .build();
        client.initialize();
        return client;
    }

    private CallToolResult call(McpSyncClient client, String tool, Map<String, ?> arguments) {
        Map<String, Object> all = new HashMap<>(Map.of("space", "DEFAULT", "graph", graph.name()));
        all.putAll(arguments);
        return client.callTool(CallToolRequest.builder(tool)
                .arguments(tool.equals("list_graphs") ? Map.of() : all)
                .build());
    }

    private static String text(CallToolResult result) {
        return result.content().stream()
                .map(part -> ((TextContent) part).text())
                .collect(Collectors.joining("\n"));
    }

    private String good(McpSyncClient client, String tool, Map<String, ?> arguments) {
        CallToolResult result = call(client, tool, arguments);
        assertThat(result.isError()).as(text(result)).isNotEqualTo(true);
        return text(result);
    }

    private String refused(McpSyncClient client, String tool, Map<String, ?> arguments) {
        CallToolResult result = call(client, tool, arguments);
        assertThat(result.isError()).as(text(result)).isTrue();
        return text(result);
    }

    @Test
    @DisplayName("AI-5: cửa MCP đóng cho tới khi quản trị viên mở; mở rồi vẫn phải có API token còn hạn")
    void closedByDefault() throws Exception {
        people.add("mcp-doc", "DEFAULT", "Người xem");
        Visitor person = Visitor.signIn(port, "mcp-doc");
        JsonNode token = person.newToken();
        Visitor assistant = Visitor.withToken(port, token.path("secret").asString());
        options.mcp(false);
        assertThat(assistant.post("/mcp", INITIALIZE)).satisfies(answer -> {
            assertThat(answer.statusCode()).isEqualTo(403);
            assertThat(answer.body()).contains("Quản trị viên chưa mở cửa");
        });
        options.mcp(true);
        assertThat(assistant.post("/mcp", INITIALIZE)).satisfies(answer -> {
            assertThat(answer.statusCode()).isEqualTo(200);
            assertThat(answer.body()).contains("list_graphs trước");
        });
        assertThat(Visitor.nobody(port).post("/mcp", INITIALIZE).statusCode()).isEqualTo(401);
        assertThat(Visitor.withToken(port, "gp_sai").post("/mcp", INITIALIZE).statusCode())
                .isEqualTo(401);
        assertThat(person.delete("/auth/tokens/" + token.path("id").asLong()).statusCode())
                .isEqualTo(200);
        assertThat(assistant.post("/mcp", INITIALIZE).statusCode()).isEqualTo(401);
    }

    @Test
    @DisplayName("Trợ lý thấy sáu việc, việc nào chỉ đọc thì ghi rõ, và tham số nào cũng có lời giải thích")
    void tools() throws Exception {
        people.add("mcp-doc", "DEFAULT", "Người xem");
        try (McpSyncClient client = connect(token("mcp-doc"))) {
            List<Tool> tools = client.listTools().tools();
            assertThat(tools)
                    .extracting(Tool::name)
                    .containsExactlyInAnyOrder(
                            "list_graphs",
                            "describe_graph",
                            "query_graph",
                            "find_vertices",
                            "search_documents",
                            "propose_changes");
            assertThat(tools)
                    .filteredOn(tool -> !tool.annotations().readOnlyHint())
                    .extracting(Tool::name)
                    .containsExactly("propose_changes");
            assertThat(tools).allSatisfy(tool -> {
                assertThat(tool.description()).isNotBlank();
                assertThat(tool.annotations().destructiveHint()).isFalse();
                ((Map<?, ?>) tool.inputSchema().get("properties"))
                        .values()
                        .forEach(parameter -> assertThat((String) ((Map<?, ?>) parameter).get("description"))
                                .isNotBlank());
            });
            assertThat(tools)
                    .filteredOn(tool -> tool.name().equals("query_graph"))
                    .allSatisfy(tool -> assertThat((List<?>) tool.inputSchema().get("required"))
                            .isEqualTo(List.of("space", "graph", "query")));
        }
    }

    @Test
    @DisplayName("Trợ lý đọc được schema, chạy được truy vấn, tìm được đỉnh theo tên gõ không dấu và đoạn tài liệu")
    void reads() throws Exception {
        documents.add(
                graph, "so-tay.txt", "Dự án Bình Minh bắt đầu từ tháng ba.".getBytes(StandardCharsets.UTF_8), false);
        people.add("mcp-doc", "DEFAULT", "Người xem");
        try (McpSyncClient client = connect(token("mcp-doc"))) {
            assertThat(good(client, "list_graphs", Map.of())).contains("space: DEFAULT, graph: " + graph.name());
            assertThat(good(client, "describe_graph", Map.of())).contains("người", "công_ty", "làm_ở", "MATCH");
            assertThat(good(
                            client,
                            "query_graph",
                            Map.of(
                                    "query",
                                    "MATCH (n:người)-[:làm_ở]->(c:công_ty) RETURN c.tên AS nơi, "
                                            + "count(n) AS số ORDER BY số DESC")))
                    .isEqualTo("nơi | số\nSao Mai | 2\nBiển Xanh | 1");
            assertThat(good(
                            client,
                            "query_graph",
                            Map.of("query", "g.V().hasLabel('người').count()", "language", "gremlin")))
                    .contains("3");
            assertThat(good(client, "find_vertices", Map.of("names", List.of("nguyen van an"))))
                    .contains("Nguyễn Văn An", "Sao Mai");
            assertThat(good(client, "find_vertices", Map.of("names", List.of("không ai tên thế này"))))
                    .contains("Không tìm thấy");
            assertThat(good(client, "search_documents", Map.of("question", "dự án bình minh")))
                    .contains("so-tay.txt, đoạn 1", "tháng ba");
        }
    }

    @Test
    @DisplayName("AI-1: trợ lý có đúng quyền của chủ token, không hơn")
    void sameRights() throws Exception {
        people.limit("mcp-hep", "DEFAULT", graph.name(), "rx", "[\"công_ty\"]", "[]");
        people.account("mcp-ngoai");
        people.limit("mcp-chi-doc", "DEFAULT", graph.name(), "r", null, null);
        try (McpSyncClient narrow = connect(token("mcp-hep"));
                McpSyncClient outsider = connect(token("mcp-ngoai"));
                McpSyncClient reader = connect(token("mcp-chi-doc"))) {
            assertThat(good(narrow, "describe_graph", Map.of()))
                    .contains("công_ty")
                    .doesNotContain("vai_trò", "giới_thiệu");
            assertThat(good(narrow, "find_vertices", Map.of("names", List.of("Nguyễn Văn An"))))
                    .contains("Không tìm thấy");
            assertThat(good(narrow, "query_graph", Map.of("query", "MATCH (n) RETURN count(n) AS số")))
                    .isEqualTo("số\n2");
            assertThat(good(outsider, "list_graphs", Map.of())).contains("chưa được xem đồ thị nào");
            assertThat(refused(outsider, "describe_graph", Map.of()))
                    .contains("Không có đồ thị này, hoặc người dùng không được xem");
            assertThat(refused(outsider, "query_graph", Map.of("query", "MATCH (n) RETURN n", "graph", "khong-co")))
                    .contains("Không có đồ thị này, hoặc người dùng không được xem");
            assertThat(good(reader, "describe_graph", Map.of())).contains("người");
            assertThat(refused(reader, "query_graph", Map.of("query", "MATCH (n) RETURN n")))
                    .contains("không có quyền làm việc này");
            assertThat(refused(
                            reader,
                            "propose_changes",
                            Map.of("title", "Thử", "vertices", List.of(vertex("người", "Người Mới")))))
                    .contains("không có quyền làm việc này");
        }
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "CREATE (n:người {tên: 'Kẻ Lạ'}) RETURN n",
                "MATCH (n:người) DETACH DELETE n",
                "MATCH (n:người) SET n.tuổi = 1 RETURN n",
                "g.V().drop()",
                "g.addV('người').property('tên', 'Kẻ Lạ')"
            })
    @DisplayName("AI-2: câu truy vấn có ghi bị từ chối, kể cả khi chủ token là quản trị không gian")
    void onlyReads(String query) throws Exception {
        people.add("mcp-quan-tri", "DEFAULT", null);
        String before = company.content(graph);
        try (McpSyncClient client = connect(token("mcp-quan-tri"))) {
            assertThat(refused(
                            client,
                            "query_graph",
                            Map.of("query", query, "language", query.startsWith("g.") ? "gremlin" : "cypher")))
                    .contains("chỉ");
        }
        assertThat(company.content(graph)).isEqualTo(before);
    }

    @Test
    @DisplayName("AI-3: thứ trợ lý đề xuất chỉ được ghi sau khi có người nhận trên trang Duyệt đề xuất")
    void proposes() throws Exception {
        people.add("mcp-ghi", "DEFAULT", "Người sửa");
        Visitor person = Visitor.signIn(port, "mcp-ghi");
        String before = company.content(graph);
        try (McpSyncClient client = connect(person.newToken().path("secret").asString())) {
            assertThat(good(
                            client,
                            "propose_changes",
                            Map.of(
                                    "title",
                                    "Nhân viên mới",
                                    "vertices",
                                    List.of(vertex("người", "Phạm Dung")),
                                    "edges",
                                    List.of(Map.of("label", "làm_ở", "from", "Phạm Dung", "to", "Sao Mai")))))
                    .contains("Đã gửi đề xuất số", "Chưa có gì được ghi");
        }
        assertThat(company.content(graph)).isEqualTo(before);
        String proposals = "/graphspaces/DEFAULT/graphs/" + graph.name() + "/proposals";
        assertThat(person.get(proposals).body()).contains("\"name\":\"Nhân viên mới\"");
        long id = sql.sql("select id from proposal where graph_id = ?")
                .param(graph.id())
                .query(Long.class)
                .single();
        assertThat(person.post(proposals + "/" + id + "/decisions", Map.of("decision", "ACCEPT"))
                        .body())
                .contains("\"failed\":[]");
        assertThat(company.content(graph)).isNotEqualTo(before).contains("Phạm Dung");
    }

    private static Map<String, Object> vertex(String label, String name) {
        return Map.of("label", label, "name", name, "properties", Map.of("tên", name));
    }

    @Test
    @DisplayName("Lỗi trả về thành lời cho trợ lý đọc mà sửa, và việc nào trợ lý làm "
            + "cũng có trong nhật ký, không kèm nội dung")
    void errorsAndAudit() throws Exception {
        people.add("mcp-nhat-ky", "DEFAULT", "Người xem");
        try (McpSyncClient client = connect(token("mcp-nhat-ky"))) {
            assertThat(refused(client, "query_graph", Map.of("query", "MATCH (n:người RETURN n")))
                    .isNotBlank()
                    .doesNotContain("Exception");
            assertThat(refused(client, "query_graph", Map.of("query", "MATCH (n) RETURN n", "language", "sql")))
                    .contains("cypher hoặc gremlin");
            assertThat(refused(client, "find_vertices", Map.of("names", List.of())))
                    .contains("Chưa có tên nào");
        }
        List<Map<String, Object>> log = sql.sql(
                        "select action, space, graph, status from audit_log where username = 'mcp-nhat-ky' "
                                + "and action like 'Trợ lý AI%' order by id")
                .query()
                .listOfRows();
        assertThat(log)
                .hasSize(3)
                .allSatisfy(
                        row -> assertThat(row).containsEntry("space", "DEFAULT").containsEntry("graph", graph.name()));
        assertThat(log)
                .extracting(row -> row.get("action"))
                .containsExactly("Trợ lý AI: query_graph", "Trợ lý AI: query_graph", "Trợ lý AI: find_vertices");
        assertThat(log)
                .extracting(row -> row.get("status"))
                .as("câu trả lời mang mã 200 nhưng nhật ký phải nói là không được")
                .containsOnly(400);
    }
}
