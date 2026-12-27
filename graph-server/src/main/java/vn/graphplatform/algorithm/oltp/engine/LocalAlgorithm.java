package vn.graphplatform.algorithm.oltp.engine;

import java.util.Map;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;

/** Một thuật toán đi từ vài đỉnh, đọc đồ thị tới đâu tính tới đó. */
@FunctionalInterface
public interface LocalAlgorithm {
    TraversalResult run(GraphWalker graphWalker, AlgorithmParameters algorithmParameters);

    /** Những thuật toán gần giống nhau được viết chung một lớp. */
    interface Group {
        /** Tên trong địa chỉ web → thuật toán. */
        Map<String, LocalAlgorithm> algorithms();
    }
}
