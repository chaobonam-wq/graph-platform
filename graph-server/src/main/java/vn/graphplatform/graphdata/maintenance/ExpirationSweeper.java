package vn.graphplatform.graphdata.maintenance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.session.GraphSessions;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.store.model.Table;

/** Dọn đỉnh và cạnh đã hết thời hạn sống. Người đọc không thấy chúng từ lúc hết hạn, ở đây chỉ là lấy lại chỗ. */
@Component
public class ExpirationSweeper {
    private static final Logger LOG = LoggerFactory.getLogger(ExpirationSweeper.class);

    private final GraphSessions data;
    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;

    ExpirationSweeper(GraphSessions data, GraphCatalog graphs, SchemaCatalog schemas) {
        this.data = data;
        this.graphs = graphs;
        this.schemas = schemas;
    }

    @Scheduled(fixedDelayString = "${graph.element.sweep-every:1m}")
    void sweepAll() {
        for (Graph graph : graphs.all()) {
            try {
                if (schemas.of(graph).everyLabel().stream().anyMatch(label -> label.ttl() > 0)) {
                    CurrentUser.asSystem(() -> {
                        sweep(graph);
                        return null;
                    });
                }
            } catch (RuntimeException e) {
                LOG.warn("Chưa dọn được dữ liệu hết hạn của đồ thị {}, sẽ thử lại sau", graph.id(), e);
            }
        }
    }

    public void sweep(Graph graph) {
        data.batches(
                graph,
                Table.EXPIRY,
                new byte[0],
                ElementCodec.expiredBy(System.currentTimeMillis()),
                done -> {},
                keys -> {
                    for (byte[] key : keys) {
                        byte[] owner = ElementCodec.keyInExpiry(key);
                        if (ElementCodec.edgeInExpiry(key)) {
                            data.writing(graph, editor -> editor.removeExpiredEdge(owner));
                        } else {
                            data.writing(graph, editor -> editor.removeExpiredVertex(ElementCodec.vertexId(owner)));
                        }
                    }
                });
    }
}
