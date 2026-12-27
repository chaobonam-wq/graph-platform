package vn.graphplatform.operations.monitor.application;

import static vn.graphplatform.shared.error.DomainException.check;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.RunningWork;
import vn.graphplatform.operations.application.DisplayNames;
import vn.graphplatform.query.api.QueryStatistics;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.model.Task;

/** Chuyện đang xảy ra trên mọi đồ thị: đồ thị nào nặng, câu nào đang chạy, câu nào tốn máy, tác vụ nào hỏng. */
@Service
public class GraphActivityService {
    private static final int MOST_GRAPHS = 50;
    private static final int MOST_QUERIES = 100;
    private static final int LONGEST_PERIOD = 24 * 90;

    private final RunningWork running;
    private final GraphCatalog graphs;
    private final GraphSizes sizes;
    private final BackgroundTasks tasks;
    private final DisplayNames displayNames;
    private final QueryStatistics queries;

    GraphActivityService(
            RunningWork running,
            GraphCatalog graphs,
            GraphSizes sizes,
            BackgroundTasks tasks,
            DisplayNames displayNames,
            QueryStatistics queries) {
        this.running = running;
        this.graphs = graphs;
        this.sizes = sizes;
        this.tasks = tasks;
        this.displayNames = displayNames;
        this.queries = queries;
    }

    /** Số đỉnh và số cạnh là ước lượng, xem {@link GraphSizes.Size}. */
    record GraphSize(
            String space, String spaceNickname, String graph, String nickname, long bytes, long vertices, long edges) {}

    /**
     * @param place nơi tác vụ chạy, viết bằng tên hiển thị
     * @param problem lý do hỏng, null nếu không hỏng
     */
    record AnyTask(
            long id,
            String space,
            String graph,
            String place,
            String type,
            String name,
            Task.Status status,
            int progress,
            boolean system,
            String creator,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            String problem) {}

    /** @param place nơi câu này chạy, viết bằng tên hiển thị */
    record Query(
            long id,
            String username,
            String space,
            String graph,
            String place,
            String content,
            boolean background,
            long milliseconds,
            long reads) {}

    /**
     * Những lần chạy có chung một dạng câu, xem {@link QueryStatistics.Usage}.
     *
     * @param share phần thời gian của dạng câu này trong tổng thời gian của các dạng câu được liệt kê, từ 0 tới 1
     */
    record CostlyQuery(
            String space,
            String graph,
            String place,
            Language language,
            String shape,
            String sample,
            long times,
            long average,
            long longest,
            long total,
            double share,
            long reads,
            long failed,
            LocalDateTime lastRun) {}

    public Page<GraphSize> graphs(String query, Paging paging) {
        DisplayNames.Known known = displayNames.known();
        List<Graph> found = Names.search(
                graphs.all(),
                query,
                graph -> graph.space() + " " + graph.name() + " " + known.of(graph.space(), graph.name()));
        return Page.cut(found, paging.all() ? new Paging(1, MOST_GRAPHS) : paging)
                .map(graph -> {
                    GraphSizes.Size size = sizes.of(graph);
                    return new GraphSize(
                            graph.space(),
                            known.space(graph.space()),
                            graph.name(),
                            graph.nickname(),
                            size.bytes(),
                            size.vertices(),
                            size.edges());
                });
    }

    public List<Query> running() {
        DisplayNames.Known known = displayNames.known();
        return running.list().stream()
                .map(one -> new Query(
                        one.id(),
                        one.username(),
                        one.space(),
                        one.graph(),
                        known.of(one.space(), one.graph()),
                        one.content(),
                        one.background(),
                        one.milliseconds(),
                        one.reads()))
                .toList();
    }

    /** Dạng câu nào chiếm nhiều thời gian của máy chủ nhất trong những giờ qua. */
    public List<CostlyQuery> costlyQueries(int hours) {
        check(hours >= 1 && hours <= LONGEST_PERIOD, "Khoảng thời gian phải từ 1 tới %d giờ", LONGEST_PERIOD);
        List<QueryStatistics.Usage> found =
                queries.costliest(LocalDateTime.now().minusHours(hours), MOST_QUERIES);
        double all = Math.max(
                1, found.stream().mapToLong(QueryStatistics.Usage::total).sum());
        Map<Long, Graph> known = byId();
        DisplayNames.Known names = displayNames.known();
        return found.stream()
                .filter(one -> known.containsKey(one.graphId()))
                .map(one -> {
                    Graph graph = known.get(one.graphId());
                    return new CostlyQuery(
                            graph.space(),
                            graph.name(),
                            names.of(graph.space(), graph.name()),
                            one.language(),
                            one.shape(),
                            one.sample(),
                            one.times(),
                            one.average(),
                            one.longest(),
                            one.total(),
                            one.total() / all,
                            one.reads(),
                            one.failed(),
                            one.lastRun());
                })
                .toList();
    }

    public void stop(long id) {
        running.stop(id);
    }

    /** Tác vụ đang chạy và đang chờ của mọi đồ thị. */
    public List<AnyTask> tasks() {
        return view(tasks.unfinished());
    }

    /** Tác vụ hỏng trong một ngày qua của mọi đồ thị. */
    public List<AnyTask> failedTasks() {
        return view(tasks.failed(MonitorService.yesterday()));
    }

    private Map<Long, Graph> byId() {
        return graphs.all().stream().collect(Collectors.toMap(Graph::id, Function.identity()));
    }

    private List<AnyTask> view(List<Task> some) {
        Map<Long, Graph> known = byId();
        DisplayNames.Known names = displayNames.known();
        return some.stream()
                .filter(task -> known.containsKey(task.graphId()))
                .map(task -> {
                    Graph graph = known.get(task.graphId());
                    return new AnyTask(
                            task.id(),
                            graph.space(),
                            graph.name(),
                            names.of(graph.space(), graph.name()),
                            task.type(),
                            task.name(),
                            task.status(),
                            task.progress(),
                            task.system(),
                            task.creator(),
                            task.createdAt(),
                            task.updatedAt(),
                            task.result());
                })
                .toList();
    }
}
