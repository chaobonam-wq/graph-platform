package vn.graphplatform.algorithm.olap.engine;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntToDoubleFunction;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.schema.model.PropertyKey.DataType;

/** Một lần chạy thuật toán trên toàn đồ thị: tham số, đồ thị đã nạp, và cách chia việc cho nhiều luồng. */
public final class AlgorithmRun implements AutoCloseable {
    /** Ước lượng bộ nhớ cho mỗi đỉnh, mỗi cạnh, gồm cả phần thuật toán dùng để tính. */
    private static final long PER_VERTEX = 400;

    private static final long PER_VERTEX_AND_THREAD = 40;
    private static final long PER_EDGE = 48;
    /** Hàng xóm cả hai chiều phải nằm vừa trong một mảng. */
    private static final int MOST = 1_000_000_000;

    private static final int LOADED = 20;
    private static final int COMPUTED = 90;
    private static final int CHUNK = 1024;

    private final Graph graph;
    private final ExecutionService runner;
    private final CypherFilter cypherFilter;
    private final AlgorithmMemory algorithmMemory;
    private final IntConsumer progress;
    public final AlgorithmParameters algorithmParameters;
    private final int threads;
    private final Thread main = Thread.currentThread();
    private ExecutorService workers;
    private volatile boolean stopped;
    private long taken;
    private final AtomicInteger percent = new AtomicInteger();

    /** @param progress nhận số phần trăm đã làm; ném lỗi ra thì việc dừng */
    AlgorithmRun(
            Graph graph,
            AlgorithmParameters algorithmParameters,
            ExecutionService runner,
            CypherFilter cypherFilter,
            AlgorithmMemory algorithmMemory,
            IntConsumer progress) {
        this.graph = graph;
        this.algorithmParameters = algorithmParameters;
        this.runner = runner;
        this.cypherFilter = cypherFilter;
        this.algorithmMemory = algorithmMemory;
        this.progress = progress;
        int cores = Runtime.getRuntime().availableProcessors();
        this.threads =
                (int) Math.min(cores, algorithmParameters.whole("compute.parallel", Math.ceilDiv(cores, 2), 1, 1000));
    }

    /** Số vòng lặp tối đa. */
    public int maxStep() {
        return (int) algorithmParameters.whole("compute.max_step", 10, 1, 10_000);
    }

    /**
     * Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa {@code filter.vertex_expr}, {@code filter.edge_expr}.
     *
     * @param weight thuộc tính số của cạnh cần nạp cùng; null nếu không cần. Cạnh không có thuộc tính này thì trọng số
     *     là {@link Double#NaN}
     * @param conditions điều kiện viết bằng Cypher về đỉnh {@code n}; những đỉnh thỏa được ghi vào
     *     {@link InMemoryGraph#marked}
     */
    public InMemoryGraph load(String weight, String... conditions) {
        return runner.readAll(
                graph,
                view -> {
                    if (weight != null) {
                        DataType type = view.schema().property(weight).dataType();
                        check(type.ordered(), "Thuộc tính '%s' phải là số hoặc thời điểm", weight);
                    }
                    long vertices = view.countVertices(List.of());
                    long edges = view.countEdges(List.of());
                    check(vertices <= MOST && edges <= MOST, "Đồ thị quá lớn: tối đa %d đỉnh và %d cạnh", MOST, MOST);
                    reserve(vertices * (PER_VERTEX + PER_VERTEX_AND_THREAD * threads) + edges * PER_EDGE);
                    return new GraphLoader(this, view, cypherFilter, (int) vertices, (int) edges)
                            .load(weight, conditions);
                },
                this::alive);
    }

    /** Đọc cả đồ thị mà không cần nạp vào bộ nhớ. */
    public <T> T read(Function<LimitedGraphSession, T> work) {
        return runner.readAll(graph, work, this::alive);
    }

    /**
     * Tìm những chỗ khớp với một mẫu viết bằng Cypher.
     *
     * @param row nhận các giá trị khớp với tên trong mẫu, trả về false thì dừng
     * @return các tên đó
     */
    public List<String> match(String pattern, Predicate<List<Object>> row) {
        List<String> columns = new ArrayList<>();
        runner.readAll(
                graph,
                view -> {
                    cypherFilter.run(view, "MATCH " + pattern + "\nRETURN *", columns::addAll, row);
                    return null;
                },
                this::alive);
        return columns;
    }

    /** Giữ thêm chừng này byte cho tới hết việc, báo lỗi nếu không đủ. */
    public void reserve(long bytes) {
        algorithmMemory.take(bytes);
        taken += bytes;
    }

    /** Đỉnh ghi ở ô {@code field}. */
    public int vertex(InMemoryGraph inMemoryGraph, String field) {
        String id = algorithmParameters.text(field);
        check(id != null, "Chưa nhập '%s'", field);
        return inMemoryGraph.find(field, id);
    }

    /** Chọn ra một phần các số từ 0 tới {@code size - 1}, ít nhất một số. Lần nào cũng chọn như nhau. */
    public int[] sample(int size, double rate) {
        return Arrays.stream(shuffled(size), 0, (int) Math.ceil(size * rate))
                .sorted()
                .toArray();
    }

    /** Các số từ 0 tới {@code size - 1} theo thứ tự lộn xộn, nhưng lần nào cũng lộn xộn như nhau. */
    public int[] shuffled(int size) {
        int[] all = IntStream.range(0, size).toArray();
        Random random = new Random(size);
        for (int i = size - 1; i > 0; i--) {
            int other = random.nextInt(i + 1);
            int kept = all[i];
            all[i] = all[other];
            all[other] = kept;
        }
        return all;
    }

    /** Làm {@code work} cho mọi số từ 0 tới {@code size - 1}, chia cho các luồng. */
    public void each(int size, IntConsumer work) {
        share(Math.ceilDiv(size, CHUNK), chunk -> {
            for (int i = chunk * CHUNK; i < Math.min(size, (chunk + 1) * CHUNK); i++) {
                work.accept(i);
            }
        });
    }

    /** Cộng theo từng khúc cố định rồi mới cộng các khúc, nên dùng bao nhiêu luồng cũng ra đúng một số. */
    public double sum(int size, IntToDoubleFunction value) {
        double[] parts = new double[Math.ceilDiv(size, CHUNK)];
        share(parts.length, chunk -> {
            double sum = 0;
            for (int i = chunk * CHUNK; i < Math.min(size, (chunk + 1) * CHUNK); i++) {
                sum += value.applyAsDouble(i);
            }
            parts[chunk] = sum;
        });
        return Arrays.stream(parts).sum();
    }

    /** Như {@link #each}, dành cho phần việc nặng: mỗi lần nhận đúng một số. */
    public void share(int size, IntConsumer work) {
        AtomicInteger next = new AtomicInteger();
        Runnable worker = () -> {
            for (int i = next.getAndIncrement(); i < size; i = next.getAndIncrement()) {
                alive();
                work.accept(i);
            }
        };
        List<Future<?>> others = new ArrayList<>();
        if (threads > 1 && size > 1) {
            if (workers == null) {
                workers = Executors.newFixedThreadPool(
                        threads - 1,
                        Thread.ofPlatform().daemon().name("algorithm-", 1).factory());
            }
            for (int i = 1; i < Math.min(threads, size); i++) {
                others.add(workers.submit(worker));
            }
        }
        try {
            worker.run();
            for (Future<?> other : others) {
                await(other);
            }
        } catch (RuntimeException | Error e) {
            stopped = true;
            throw e;
        }
    }

    private void await(Future<?> other) {
        while (true) {
            try {
                other.get(200, TimeUnit.MILLISECONDS);
                return;
            } catch (TimeoutException e) {
                alive();
            } catch (ExecutionException e) {
                if (e.getCause() instanceof RuntimeException known) {
                    throw known;
                }
                if (e.getCause() instanceof Error error) {
                    throw error;
                }
                throw new IllegalStateException(e.getCause());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Bị dừng khi đang chờ các luồng khác", e);
            }
        }
    }

    /** Gọi đều đặn trong vòng lặp dài, để việc dừng được khi bị hủy. */
    public void alive() {
        if (stopped) {
            throw new CancellationException();
        }
        // Chỉ luồng chính được báo tiến độ; các luồng khác dừng theo khi luồng chính dừng.
        if (Thread.currentThread() == main) {
            progress.accept(percent.get());
        }
    }

    /** Phần tính toán đã xong {@code done} trên {@code all} phần. */
    public void progress(long done, long all) {
        percent.accumulateAndGet(
                LOADED + (int) ((COMPUTED - LOADED) * Math.min(done, all) / Math.max(1, all)), Math::max);
        alive();
    }

    /** Đã nạp được {@code done} trên {@code all} đỉnh và cạnh. */
    public void loaded(long done, long all) {
        percent.set((int) (LOADED * done / Math.max(1, all)));
    }

    @Override
    public void close() {
        stopped = true;
        if (workers != null) {
            workers.shutdownNow();
        }
        algorithmMemory.giveBack(taken);
    }
}
