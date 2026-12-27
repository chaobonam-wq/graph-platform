package vn.graphplatform.algorithm.olap.engine;

import java.util.Map;

/** Một thuật toán tính trên toàn đồ thị. */
@FunctionalInterface
public interface GlobalAlgorithm {
    AlgorithmOutcome run(AlgorithmRun algorithmRun);

    /** Những thuật toán gần giống nhau được viết chung một lớp. */
    interface Group {
        /** Tên mà màn hình gửi lên → thuật toán. */
        Map<String, GlobalAlgorithm> algorithms();
    }
}
