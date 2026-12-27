package vn.graphplatform.algorithm.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.forbidden;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.algorithm.olap.embedding.EmbeddingLayout;
import vn.graphplatform.algorithm.similar.SimilarResult;
import vn.graphplatform.algorithm.similar.SimilarResult.Preparing;
import vn.graphplatform.algorithm.similar.SimilarResult.Similar;
import vn.graphplatform.algorithm.similar.SimilarSearch;
import vn.graphplatform.algorithm.similar.SimilarSearch.VectorReader;
import vn.graphplatform.algorithm.similar.SimilarityAspect;
import vn.graphplatform.algorithm.similar.SimilarityScorer;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.api.AlgorithmResults.Head;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.model.Task;

/**
 * Tìm đỉnh giống một đỉnh cho trước, bằng các vector mà thuật toán {@link AlgorithmResults#VECTORS} đã tính.
 *
 * <p>So với từng vector của mọi đỉnh cùng loại, không dùng chỉ mục gần đúng: một trăm nghìn đỉnh chỉ mất một phần nhỏ
 * của giây, kết quả luôn đúng, và người hỏi đổi được các mặt cần so mà không phải tính lại.
 */
@Service
public class SimilarService {
    private static final int MOST = 50;

    private final AlgorithmResults results;
    private final BackgroundTasks tasks;
    private final ExecutionService runner;
    private final JsonMapper json;

    SimilarService(AlgorithmResults results, BackgroundTasks tasks, ExecutionService runner, JsonMapper json) {
        this.results = results;
        this.tasks = tasks;
        this.runner = runner;
        this.json = json;
    }

    /** @param by các mặt cần so, rỗng là quan hệ và hoạt động */
    public SimilarResult find(Graph graph, String vertex, Collection<SimilarityAspect> by, int limit) {
        check(limit > 0 && limit <= MOST, "Mỗi lần tìm được từ 1 tới %d đỉnh", MOST);
        Task last = lastPreparing(graph);
        Preparing preparing =
                last == null || last.status().finished() ? null : new Preparing(last.id(), last.progress());
        String failure = last != null && last.status() == Task.Status.FAILED
                ? tasks.get(graph, last.id()).result()
                : null;
        return runner.runNow(graph, "Tìm đỉnh giống nhau", view -> {
            if (!view.whole()) {
                throw forbidden("Muốn tìm đỉnh giống nhau thì phải được xem cả đồ thị, vì "
                        + "điểm được tính từ mọi dữ liệu trong đó");
            }
            Vertex asked = view.find(vertex).orElseThrow(() -> missing("Không có đỉnh '%s'", vertex));
            return find(view, graph, asked, by, limit).describe(preparing, failure);
        });
    }

    /** Lần chuẩn bị vector gần nhất, null nếu chưa lần nào. */
    private Task lastPreparing(Graph graph) {
        return tasks
                .page(graph, Language.ALGORITHM.task(), null, AlgorithmResults.VECTORS, new Paging(1, 1))
                .records()
                .stream()
                .findFirst()
                .orElse(null);
    }

    /**
     * Kết quả tìm, chưa kèm tình trạng chuẩn bị vector.
     *
     * @param computedAt vector được tính lúc nào, null nếu chưa tính
     * @param known đỉnh đang hỏi đã có vector chưa
     */
    private record Search(LocalDateTime computedAt, boolean known, List<Similar> similar) {
        SimilarResult describe(Preparing preparing, String failure) {
            return new SimilarResult(preparing, failure, computedAt, known, similar);
        }
    }

    private Search find(
            LimitedGraphSession view, Graph graph, Vertex asked, Collection<SimilarityAspect> by, int limit) {
        Head head = results.vectors(graph);
        if (head == null) {
            return new Search(null, false, List.of());
        }
        // Dòng đầu tiên ghi các vector được xếp thế nào.
        String written =
                (String) results.rows(graph, head.id(), 0, 1).getFirst().value();
        EmbeddingLayout layout = json.readValue(written, EmbeddingLayout.class);
        long position = results.position(graph, head.id(), asked.id());
        if (position < 0) {
            return new Search(layout.computedAt(), false, List.of());
        }
        EmbeddingLayout.Kind kind = layout.kinds().stream()
                .filter(one -> position >= one.first() && position < one.first() + one.size())
                .findFirst()
                .orElseThrow();
        VectorReader vectors = (from, count) -> results.rows(graph, head.id(), from, count);
        SimilarityScorer scorer = new SimilarityScorer(
                kind, (byte[]) vectors.read(position, 1).getFirst().value());
        List<SimilarityAspect> aspects = aspectsToCompare(by, scorer);
        SimilarSearch search = new SimilarSearch(view, layout, asked, scorer);
        return new Search(layout.computedAt(), true, search.find(vectors, kind, aspects, limit));
    }

    private static List<SimilarityAspect> aspectsToCompare(Collection<SimilarityAspect> by, SimilarityScorer scorer) {
        Collection<SimilarityAspect> wanted =
                by.isEmpty() ? List.of(SimilarityAspect.RELATIONS, SimilarityAspect.ACTIVITY) : by;
        List<SimilarityAspect> aspects =
                wanted.stream().distinct().filter(scorer::has).toList();
        check(!aspects.isEmpty(), "Đỉnh này không có gì để so ở những mặt đã chọn. Hãy chọn thêm mặt khác");
        return aspects;
    }
}
