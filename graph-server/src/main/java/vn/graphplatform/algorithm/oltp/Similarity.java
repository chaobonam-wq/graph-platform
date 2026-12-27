package vn.graphplatform.algorithm.oltp;

import java.util.Map;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.algorithm.oltp.engine.GraphWalker;
import vn.graphplatform.algorithm.oltp.engine.LocalAlgorithm;
import vn.graphplatform.algorithm.oltp.engine.TraversalResult;

/**
 * Tìm những đỉnh có phần lớn hàng xóm trùng với một đỉnh cho trước. Vẽ ra thì hai đỉnh nằm hai đầu, các hàng xóm chung
 * nằm giữa, trông như con thoi (Fusiform Similarity).
 */
@Component
class Similarity implements LocalAlgorithm.Group {
    @Override
    public Map<String, LocalAlgorithm> algorithms() {
        return Map.of("fusiformsimilarity", Similarity::fusiform);
    }

    private static TraversalResult fusiform(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        return new FusiformSearch(graphWalker, algorithmParameters).run();
    }
}
