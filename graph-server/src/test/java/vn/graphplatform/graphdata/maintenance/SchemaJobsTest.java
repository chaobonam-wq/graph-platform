package vn.graphplatform.graphdata.maintenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.Fixture;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.schema.api.SchemaCopies;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/** Dữ liệu có sẵn đổi theo schema. */
@AppTest
class SchemaJobsTest {
    @Autowired
    Fixture app;

    @Autowired
    private SchemaCopies copies;

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    @Autowired
    TransactionTemplate transaction;

    private String url(Graph graph, String rest) {
        return "/api/v1.3/graphspaces/DEFAULT/graphs/" + graph.name() + rest;
    }

    /** Mỗi yêu cầu HTTP xong là danh tính trên luồng này bị bỏ, nên phải đặt lại. */
    private void send(MockHttpServletRequestBuilder request) throws Exception {
        SecurityContext before = SecurityContextHolder.getContext();
        web.perform(request.with(people.as("admin"))).andExpect(status().isOk());
        SecurityContextHolder.setContext(before);
    }

    @Test
    @DisplayName("Xóa loại đỉnh, loại cạnh: không thấy nữa ngay, dữ liệu được dọn ở nền, rồi tên dùng lại được")
    void removeLabels() throws Exception {
        Graph graph = app.graph(Fixture.SCHEMA);
        app.data.write(graph, editor -> {
            for (int i = 0; i < 1200; i++) {
                editor.addVertex("người", null, Map.of("tên", "p" + i, "tuổi", i % 90));
                if (i > 0) {
                    editor.addEdge("quen", "1:p" + (i - 1), "1:p" + i, null);
                }
            }
            return editor.addVertex("công ty", "c", null);
        });
        for (String label : List.of("quen", "chuyển tiền", "làm ở", "nghỉ ở", "gắn với")) {
            send(delete(url(graph, "/schema/edgelabels")).param("names", label));
        }
        assertThat(app.data.<Long>reading(
                        graph, view -> view.edges(Search.all()).count()))
                .isZero();
        send(delete(url(graph, "/schema/vertexlabels")).param("names", "người"));
        assertThat(app.data.<Long>reading(
                        graph, view -> view.vertices(Search.all()).count()))
                .isEqualTo(1);
        app.awaitTasks(graph);
        app.assertConsistent(graph);
        app.data.reading(graph, view -> {
            assertThat(Fixture.rows(view, Table.OUT)).isEmpty();
            assertThat(Fixture.rows(view, Table.INDEX)).isEmpty();
            assertThat(Fixture.rows(view, Table.VERTEX)).hasSize(1);
            return null;
        });
        app.schemas.run(graph, "schema.vertexLabel('người').properties('tên').primaryKeys('tên').create()");
        assertThat(app.person(graph, "An", Map.of()).id()).isEqualTo("4:An");
    }

    @Test
    @DisplayName("Chỉ mục duy nhất dựng trên dữ liệu bị trùng thì hỏng; sửa dữ liệu rồi dựng lại thì được")
    void uniqueOnDuplicates() throws Exception {
        Graph graph = app.graph(Fixture.SCHEMA);
        app.person(graph, "An", Map.of("tuổi", 30));
        app.person(graph, "Bình", Map.of("tuổi", 30));
        app.schemas.run(graph, "schema.indexLabel('một_tuổi').onV('người').by('tuổi').unique().create()");
        app.awaitTasks(graph);
        assertThat(uniqueStatus(graph)).isEqualTo(Status.INVALID);
        app.person(graph, "Chi", Map.of("tuổi", 30));
        app.data.write(graph, editor -> editor.updateVertex("1:Bình", Map.of("tuổi", 31)));
        app.data.removeVertex(graph, "1:Chi");
        send(post(url(graph, "/schema/propertyindexes/một_tuổi/rebuild")));
        app.awaitTasks(graph);
        assertThat(uniqueStatus(graph)).isEqualTo(Status.CREATED);
        assertThatThrownBy(() -> app.person(graph, "Dũng", Map.of("tuổi", 31))).isInstanceOf(DomainException.class);
        app.assertConsistent(graph);
    }

    private Status uniqueStatus(Graph graph) {
        return app.schema(graph).vertexLabel("người").propertyIndexes().stream()
                .filter(index -> index.name().equals("một_tuổi"))
                .findFirst()
                .orElseThrow()
                .status();
    }

    @Test
    @DisplayName("Bỏ chỉ mục thì các dòng của nó được dọn")
    void removeIndex() throws Exception {
        Graph graph = app.graph(Fixture.SCHEMA);
        app.person(graph, "An", Map.of("tuổi", 30, "thành phố", "Huế"));
        send(put(url(graph, "/schema/vertexlabels/người"))
                .contentType("application/json")
                .content("{\"remove_property_indexes\": [\"theo_tuổi\"], \"style\": {\"color\": \"#ff0000\"}}"));
        assertThat(app.names(graph, new Condition("tuổi", Operator.EQ, 30))).containsExactly("An");
        app.awaitTasks(graph);
        assertThat(app.schema(graph).vertexLabel("người").propertyIndexes()).hasSize(4);
        assertThat(app.schema(graph).vertexLabel("người").style())
                .containsEntry("color", "#ff0000")
                .containsEntry("size", "NORMAL");
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("TSK-1, SCH-11: đổi schema bị hủy thì tác vụ cũng không có, schema trong bộ nhớ vẫn đúng")
    void rollback() {
        Graph graph = app.graph(Fixture.SCHEMA);
        Schema before = app.schema(graph);
        transaction.executeWithoutResult(status -> {
            app.schemas.run(graph, "schema.indexLabel('hủy').onV('người').by('thành phố', 'tên').secondary().create()");
            assertThat(app.schema(graph).vertexLabel("người").propertyIndexes()).hasSize(6);
            status.setRollbackOnly();
        });
        assertThat(app.tasks.busy(graph)).isFalse();
        assertThat(app.schema(graph).vertexLabel("người")).isEqualTo(before.vertexLabel("người"));
        assertThatThrownBy(() -> app.schemas.run(graph, """
                schema.propertyKey('được').create();
                schema.propertyKey('tên').create();
                """)).hasMessageContaining("Dòng 2");
        assertThatThrownBy(() -> app.schema(graph).property("được")).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("SCH-10: nhiều người đổi schema cùng lúc thì lần lượt từng người, mỗi lần tăng phiên bản một bậc")
    void changesTakeTurns() throws Exception {
        Graph graph = app.graph(null);
        long before = app.schema(graph).version();
        List<Callable<Void>> people = IntStream.range(0, 8)
                .<Callable<Void>>mapToObj(i -> () -> CurrentUser.asSystem(() -> {
                    app.schemas.run(graph, "schema.propertyKey('p" + i + "').create()");
                    return null;
                }))
                .toList();
        try (ExecutorService threads = Executors.newFixedThreadPool(8)) {
            for (Future<Void> done : threads.invokeAll(people)) {
                done.get();
            }
        }
        Schema after = app.schema(graph);
        assertThat(after.version()).isEqualTo(before + 8);
        assertThat(after.properties())
                .extracting(PropertyKey::id)
                .containsExactlyInAnyOrder(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);
    }

    @Test
    @DisplayName("SCH-17: chép schema sang đồ thị khác thì giữ nguyên số hiệu, kể cả khoảng trống do đã xóa")
    void restoredWithSameNumbers() {
        Graph source = app.graph("schema.propertyKey('bỏ').create(); schema.propertyKey('tên').create(); "
                + "schema.propertyKey('bỏ').remove()");
        Graph copy = app.graph(null);
        copies.restore(copy, copies.export(source));
        app.schemas.run(copy, "schema.propertyKey('sau').create()");
        assertThat(app.schema(copy).property("tên").id()).isEqualTo(2);
        assertThat(app.schema(copy).property("sau").id()).isEqualTo(3);
    }

    @Test
    @DisplayName("GRA-7, GRA-8: nhân bản có đủ dữ liệu và chỉ mục, không dính tới bản gốc; xóa trắng thì mất cả schema")
    void copyAndClear() {
        Graph source = app.graph(Fixture.SCHEMA);
        app.person(source, "An", Map.of("tuổi", 30));
        app.person(source, "Bình", Map.of("tuổi", 40));
        app.data.write(source, editor -> editor.addEdge("quen", "1:An", "1:Bình", null));
        Graph copy = app.lifecycle.copy(source, "DEFAULT", source.name() + "b", null, true);
        app.data.removeVertex(source, "1:An");
        assertThat(app.names(copy, new Condition("tuổi", Operator.LT, 35))).containsExactly("An");
        assertThat(app.data.<Long>reading(copy, view -> view.edges(Search.all()).count()))
                .isEqualTo(1);
        app.assertConsistent(copy);
        app.lifecycle.clear(source);
        assertThat(app.schema(source).vertexLabels()).isEmpty();
        assertThat(app.data.<Long>reading(
                        source, view -> view.vertices(Search.all()).count()))
                .isZero();
        app.schemas.run(source, "schema.vertexLabel('mới').useAutomaticId().create()");
        assertThat(app.schema(source).vertexLabel("mới").id()).isEqualTo(4);
        Graph empty = app.lifecycle.copy(copy, "DEFAULT", source.name() + "c", null, false);
        assertThat(app.names(empty)).isEmpty();
        assertThat(app.schema(empty).vertexLabels()).hasSize(3);
    }
}
