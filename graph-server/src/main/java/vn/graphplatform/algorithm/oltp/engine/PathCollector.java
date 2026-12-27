package vn.graphplatform.algorithm.oltp.engine;

/** Gom các đường tìm được cho tới khi đủ. */
public final class PathCollector {
    public final TraversalResult result = new TraversalResult();
    private final long limit;

    /** @param limit số đường người dùng muốn lấy; dù thế nào cũng không vượt quá số kết quả máy chủ cho phép */
    public PathCollector(GraphWalker graphWalker, long limit) {
        this.limit = Math.min(limit, graphWalker.results());
    }

    /** Trả về false khi đã đủ. */
    public boolean add(TraversedPath path) {
        result.path(path);
        return !full();
    }

    public boolean full() {
        return result.paths().size() >= limit;
    }

    public TraversalResult result() {
        return result.with("limit_reached", full());
    }
}
