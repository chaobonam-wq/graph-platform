package vn.graphplatform.ingest.publish.web;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.model.Graph.Changes;
import vn.graphplatform.graphdata.api.GraphChangeReader;
import vn.graphplatform.ingest.publish.application.ChangeFeeds;
import vn.graphplatform.ingest.publish.integration.ChangeSender;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Bật, tắt và xem việc gửi thay đổi của một đồ thị ra Kafka. */
@RestController
@RequestMapping(ApiPaths.GRAPH)
class ChangeController {
    private final GraphCatalog graphs;
    private final ChangeFeeds feeds;
    private final ChangeSender sender;
    private final GraphChangeReader outbox;

    ChangeController(GraphCatalog graphs, ChangeFeeds feeds, ChangeSender sender, GraphChangeReader outbox) {
        this.graphs = graphs;
        this.feeds = feeds;
        this.sender = sender;
        this.outbox = outbox;
    }

    record Form(Changes changes) {}

    @Allow.SpaceAdmin
    @GetMapping("/changes")
    Object get(@PathVariable String space, @PathVariable String graph) {
        Graph found = graphs.get(space, graph);
        ChangeSender.State state = sender.state(found);
        boolean on = found.changes() != Changes.OFF;
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("ready", feeds.ready());
        view.put("changes", found.changes());
        view.put("topic", feeds.topic(found));
        view.put("waiting", on ? outbox.waiting(found) : 0);
        view.put("sent_at", on ? state.sentAt() : null);
        view.put("error", on ? state.error() : null);
        return view;
    }

    @Audit("Đổi việc gửi thay đổi ra Kafka")
    @Allow.SpaceAdmin
    @PutMapping("/changes")
    Object change(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
        feeds.change(graphs.get(space, graph), form.changes());
        return get(space, graph);
    }
}
