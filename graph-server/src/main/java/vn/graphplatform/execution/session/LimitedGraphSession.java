package vn.graphplatform.execution.session;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.api.GraphReadSession;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.graphdata.api.ResultPart;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.ResultSlice;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.SearchEstimate;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Values;

/** Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào {@link ExecutionBudget}. */
public final class LimitedGraphSession {
    /** Chia việc đếm một loại thành nhiều nhất chừng này khúc. */
    private static final int COUNTS = 64;

    private final GraphReadSession view;
    private final ExecutionBudget executionBudget;
    private final int results;
    private final HelperThreads helperThreads;

    public LimitedGraphSession(GraphReadSession view, ExecutionBudget executionBudget, int results) {
        this(view, executionBudget, results, HelperThreads.NONE);
    }

    /** @param helperThreads những luồng có thể giúp câu này chạy nhanh hơn */
    public LimitedGraphSession(
            GraphReadSession view, ExecutionBudget executionBudget, int results, HelperThreads helperThreads) {
        this.view = view;
        this.executionBudget = executionBudget;
        this.results = results;
        this.helperThreads = helperThreads;
    }

    /** Có thể có luồng khác giúp không. Đang ghi thì không, vì một giao dịch chỉ dùng được trên một luồng. */
    public boolean helped() {
        return helperThreads.most() > 0 && !writing();
    }

    /**
     * Lập một tổ luồng để làm nhanh hơn. Mỗi lúc một câu chỉ có một tổ, và phải đóng tổ trước khi đọc xong đồ thị.
     *
     * @param worker dựng đồ nghề cho một luồng giúp việc, từ phần đọc dữ liệu của riêng nó
     */
    public <T, R> ParallelExecutor<T, R> crew(
            Function<LimitedGraphSession, ParallelExecutor.Worker<T, R>> worker, ParallelExecutor.Lead<T, R> lead) {
        return new ParallelExecutor<>(this, helperThreads, worker, lead);
    }

    /** Cùng dữ liệu, nhưng tính vào phần khác. */
    LimitedGraphSession with(ExecutionBudget other) {
        return new LimitedGraphSession(view, other, results);
    }

    public Schema schema() {
        return view.schema();
    }

    /** Người đang đọc có xem được mọi loại không. */
    public boolean whole() {
        return view.whole();
    }

    public ExecutionBudget budget() {
        return executionBudget;
    }

    /** Số kết quả tối đa được trả về. */
    public int results() {
        return results;
    }

    /** Hình trống, để thêm dần đỉnh và cạnh. */
    public DrawableGraph picture() {
        return new DrawableGraph(view, DrawableGraph.VERTICES);
    }

    public boolean writing() {
        return view instanceof GraphWriteSession;
    }

    /** Để ghi. Nếu đang chỉ đọc thì câu được chạy lại từ đầu trong một giao dịch ghi. */
    public GraphWriteSession editor() {
        if (!(view instanceof GraphWriteSession editor)) {
            throw new WriteNeeded();
        }
        executionBudget.read();
        editor.completeLater();
        return editor;
    }

    public Vertex vertex(Object id) {
        executionBudget.read();
        return view.vertex(id);
    }

    public Edge edge(EdgeId id) {
        executionBudget.read();
        return view.edge(id);
    }

    /**
     * Bản mới nhất của đỉnh này. Câu có ghi thì bước khác có thể vừa sửa nó, nên phải đọc lại; đỉnh đã bị xóa thì vẫn
     * trả về bản cũ.
     */
    public Vertex current(Vertex known) {
        Vertex now = writing() ? vertex(known.id()) : null;
        return now != null ? now : known;
    }

    /** Như {@link #current(Vertex)}, với cạnh. */
    public Edge current(Edge known) {
        Edge now = writing() ? edge(known.id()) : null;
        return now != null ? now : known;
    }

    /**
     * Xóa đỉnh cùng mọi cạnh của nó, trả về số cạnh. Đếm cạnh trước, để đỉnh có quá nhiều cạnh bị chặn bởi giới hạn.
     */
    public long removeVertex(Object id) {
        long edges = edges(id, Direction.OUT, List.of()).count()
                + edges(id, Direction.IN, List.of())
                        .filter(edge -> !edge.source().equals(id))
                        .count();
        editor().removeVertex(id);
        return edges;
    }

    /** Tìm theo ID người dùng viết trong câu. */
    public Optional<Vertex> find(Object id) {
        return meanings(id).map(this::vertex).filter(Objects::nonNull).findFirst();
    }

    /**
     * Những ID mà người dùng có thể muốn nói tới. Chữ có thể là ID chữ, nhưng cũng có thể là UUID hoặc số viết dưới
     * dạng chữ.
     */
    public static Stream<Object> meanings(Object id) {
        return switch (id) {
            case String text ->
                Stream.of(
                                Optional.<Object>of(text),
                                uuid(text).map(Object.class::cast),
                                number(text).map(Object.class::cast))
                        .flatMap(Optional::stream);
            case Byte _, Short _, Integer _, Long _ -> Stream.of(((Number) id).longValue());
            case UUID uuid -> Stream.of(uuid);
            case null, default -> Stream.empty();
        };
    }

    public Stream<Edge> edges(Object vertex, Direction direction, List<String> labels) {
        return view.edges(vertex, direction, labels).peek(edge -> executionBudget.read());
    }

    public Stream<Vertex> vertices(Search search) {
        return view.vertices(search, executionBudget::read);
    }

    public Stream<Edge> edges(Search search) {
        return view.edges(search, executionBudget::read);
    }

    /** Chia việc tìm đỉnh thành nhiều khúc. Xem {@link GraphReadSession#vertexParts}. */
    public List<ResultPart<Vertex>> vertexParts(Search search, int most) {
        return view.vertexParts(search, most);
    }

    /** Như {@link #vertexParts}, với cạnh. */
    public List<ResultPart<Edge>> edgeParts(Search search, int most) {
        return view.edgeParts(search, most);
    }

    /**
     * Chia việc đọc các cạnh của một đỉnh. Xem
     * {@link GraphReadSession#edgeParts(Object, Direction, List, EdgeId, int)}.
     */
    public List<ResultPart<Edge>> edgeParts(
            Object vertex, Direction direction, List<String> labels, EdgeId after, int most) {
        return view.edgeParts(vertex, direction, labels, after, most);
    }

    public <T> Stream<T> open(ResultPart<T> resultPart) {
        return resultPart.open(executionBudget::read);
    }

    /** Một phần của kết quả tìm kiếm. Xem {@link GraphReadSession#vertices(Search, String, long, Runnable)}. */
    public ResultSlice<Vertex> vertices(Search search, String after, long limit) {
        return view.vertices(search, after, limit, executionBudget::read);
    }

    /** Như {@link GraphReadSession#estimate}. Không tính vào số lần đọc vì không đọc nội dung. */
    public SearchEstimate estimate(Label label, List<Condition> conditions) {
        return view.estimate(label, conditions);
    }

    public boolean matches(Element element, Condition condition) {
        return view.matches(element, List.of(condition));
    }

    /** Số đỉnh của các loại này, rỗng là mọi loại. Không tính vào số lần đọc vì không đọc nội dung. */
    public long countVertices(List<String> labels) {
        Schema schema = schema();
        return count(
                labels.isEmpty()
                        ? schema.vertexLabels().stream()
                        : labels.stream().distinct().map(schema::vertexLabel));
    }

    /** Như {@link #countVertices}, với cạnh. */
    public long countEdges(List<String> labels) {
        Schema schema = schema();
        return count(
                labels.isEmpty()
                        ? schema.edgeLabels().stream()
                        : labels.stream()
                                .map(schema::edgeLabel)
                                .flatMap(label -> schema.family(label).stream())
                                .distinct());
    }

    private long count(Stream<? extends Label> labels) {
        AtomicLong total = new AtomicLong();
        List<ToLongFunction<Runnable>> parts = labels.flatMap(
                        label -> view.countParts(label, helped() ? COUNTS : 1).stream())
                .toList();
        try (ParallelExecutor<ToLongFunction<Runnable>, Long> parallelExecutor =
                crew(one -> (part, desk) -> part.applyAsLong(one.executionBudget::step), new ParallelExecutor.Lead<>() {
                    @Override
                    public boolean work(
                            ToLongFunction<Runnable> part, ParallelExecutor.Desk<ToLongFunction<Runnable>> desk) {
                        return take(part.applyAsLong(executionBudget::step));
                    }

                    @Override
                    public boolean take(Long counted) {
                        total.addAndGet(counted);
                        return true;
                    }
                })) {
            parallelExecutor.finish(parts);
        }
        return total.get();
    }

    /**
     * Đổi một phép so sánh trong câu thành điều kiện mà miền element tìm được, có thể bằng chỉ mục. Điều kiện này có
     * thể nới hơn phép so sánh gốc nên bên gọi phải kiểm lại; rỗng nghĩa là không đổi được.
     */
    public static Optional<Condition> condition(PropertyKey key, Operator operator, Object value) {
        boolean single = key.cardinality() == PropertyKey.Cardinality.SINGLE;
        boolean range = operator != Operator.EQ && operator != Operator.IN && operator != Operator.CONTAINS;
        if (single == (operator == Operator.CONTAINS)
                || range && !key.dataType().ordered()) {
            return Optional.empty();
        }
        if (operator == Operator.IN) {
            List<Object> usable = ((Collection<?>) value)
                    .stream()
                            .map(item -> comparable(key, item))
                            .flatMap(Optional::stream)
                            .toList();
            return Optional.of(new Condition(key.name(), operator, usable));
        }
        // Số thực kiểu FLOAT bị làm tròn, nên phải lấy cả giá trị nằm đúng ở mép.
        Operator wide = key.dataType() != DataType.FLOAT
                ? operator
                : switch (operator) {
                    case GT -> Operator.GTE;
                    case LT -> Operator.LTE;
                    default -> operator;
                };
        return comparable(key, value).map(usable -> new Condition(key.name(), wide, usable));
    }

    /** Giá trị này nếu một thuộc tính kiểu đó có thể bằng nó, còn không thì rỗng. */
    private static Optional<Object> comparable(PropertyKey key, Object value) {
        return switch (key.dataType()) {
            case TEXT -> Optional.ofNullable(value instanceof String ? value : null);
            case BOOLEAN -> Optional.ofNullable(value instanceof Boolean ? value : null);
            case BYTE -> whole(value, Byte.MIN_VALUE, Byte.MAX_VALUE);
            case INT -> whole(value, Integer.MIN_VALUE, Integer.MAX_VALUE);
            case LONG -> whole(value, Long.MIN_VALUE, Long.MAX_VALUE);
            case FLOAT -> real(value, Float.MAX_VALUE);
            case DOUBLE -> real(value, Double.MAX_VALUE);
            case DATE, UUID ->
                value == null ? Optional.empty() : Optional.of(Values.parse(key.name(), key.dataType(), value));
            case BLOB -> Optional.empty();
        };
    }

    private static Optional<Object> whole(Object value, long least, long most) {
        if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
            return Optional.empty();
        }
        BigDecimal exact = new BigDecimal(number.toString());
        boolean fits =
                exact.compareTo(BigDecimal.valueOf(least)) >= 0 && exact.compareTo(BigDecimal.valueOf(most)) <= 0;
        return fits && exact.stripTrailingZeros().scale() <= 0 ? Optional.of(exact.longValue()) : Optional.empty();
    }

    private static Optional<Object> real(Object value, double most) {
        return value instanceof Number number && Math.abs(number.doubleValue()) <= most
                ? Optional.of(number)
                : Optional.empty();
    }

    private static Optional<UUID> uuid(String text) {
        return text.matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
                ? Optional.of(UUID.fromString(text))
                : Optional.empty();
    }

    private static Optional<Long> number(String text) {
        return text.matches("-?\\d{1,18}") ? Optional.of(Long.valueOf(text)) : Optional.empty();
    }
}
