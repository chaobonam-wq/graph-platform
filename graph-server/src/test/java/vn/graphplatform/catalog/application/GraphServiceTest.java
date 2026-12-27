package vn.graphplatform.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;
import vn.graphplatform.store.engine.GraphStores;
import vn.graphplatform.support.AppTest;

@AppTest
class GraphServiceTest {
    @Autowired
    GraphService graphs;

    @Autowired
    SpaceService spaces;

    @Autowired
    GraphStores stores;

    @Autowired
    TransactionTemplate transaction;

    @Test
    @DisplayName("GRA-1, GRA-2: tên đúng dạng và không trùng")
    void names() {
        spaces.create("khong_gian_a", "Không gian A", null, null);
        Graph graph = graphs.create("khong_gian_a", "mot", null, null);
        assertThat(graph.nickname()).isEqualTo("mot");
        for (String name : new String[] {"Hoa", "có_dấu", "1a", "a-b", "", "../a", "a".repeat(49), null}) {
            assertThatThrownBy(() -> graphs.create("khong_gian_a", name, null, null))
                    .isInstanceOf(DomainException.class);
        }
        assertThatThrownBy(() -> graphs.create("khong_gian_a", "mot", null, null))
                .isInstanceOfSatisfying(
                        DomainException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.CONFLICT));
        assertThat(graphs.create("DEFAULT", "mot_o_cho_khac", null, null).space())
                .isEqualTo("DEFAULT");
        assertThatThrownBy(() -> graphs.create("không có", "mot", null, null))
                .hasMessageContaining("Không có không gian");
    }

    @Test
    @DisplayName("GRA-3: nhiều người cùng tạo cũng không vượt được giới hạn của không gian")
    void limit() throws Exception {
        spaces.create("it_cho", null, null, 3);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService threads = Executors.newFixedThreadPool(6)) {
            List<Future<Boolean>> all = IntStream.range(0, 6)
                    .mapToObj(i -> threads.submit(CurrentUser.carry(() -> {
                        start.await();
                        try {
                            graphs.create("it_cho", "g" + i, null, null);
                            return true;
                        } catch (DomainException e) {
                            assertThat(e).hasMessageContaining("đã đủ 3 đồ thị");
                            return false;
                        }
                    })))
                    .toList();
            start.countDown();
            int created = 0;
            for (Future<Boolean> one : all) {
                created += one.get() ? 1 : 0;
            }
            assertThat(created).isEqualTo(3);
        }
        // GRA-5: luôn có đúng một đồ thị mặc định.
        assertThat(graphs.list("it_cho")).filteredOn(Graph::isDefault).hasSize(1);
        Graph last = graphs.list("it_cho").getLast();
        graphs.makeDefault(last);
        assertThat(graphs.list("it_cho"))
                .filteredOn(Graph::isDefault)
                .extracting(Graph::name)
                .containsExactly(last.name());
    }

    @Test
    @DisplayName("GRA-4: không xóa được không gian mặc định và không gian còn đồ thị")
    void deleteSpace() {
        spaces.create("tam", null, null, null);
        Graph graph = graphs.create("tam", "g", null, null);
        assertThatThrownBy(() -> spaces.delete("tam")).hasMessageContaining("còn đồ thị");
        assertThatThrownBy(() -> spaces.delete("DEFAULT")).hasMessageContaining("mặc định");
        graphs.delete(graph);
        spaces.delete("tam");
        assertThatThrownBy(() -> spaces.get("tam")).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("GRA-6, GRA-9: giao dịch bị hủy thì kho mới cũng bị bỏ; kho của đồ thị đã xóa được dọn ở nền")
    void stores() throws Exception {
        Graph[] created = new Graph[1];
        transaction.executeWithoutResult(status -> {
            created[0] = graphs.create("DEFAULT", "bi_huy", null, null);
            assertThat(stores.folder(created[0].store())).exists();
            status.setRollbackOnly();
        });
        assertThat(stores.folder(created[0].store())).doesNotExist();
        assertThatThrownBy(() -> graphs.get("DEFAULT", "bi_huy")).isInstanceOf(DomainException.class);

        Graph graph = graphs.create("DEFAULT", "se_xoa", null, null);
        graphs.delete(graph);
        for (int i = 0; i < 200 && stores.folder(graph.store()).toFile().exists(); i++) {
            Thread.sleep(50);
        }
        assertThat(stores.folder(graph.store())).doesNotExist();
    }
}
