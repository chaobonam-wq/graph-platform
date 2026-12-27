package vn.graphplatform.ingest.load;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.ingest.connector.Source;
import vn.graphplatform.ingest.connector.Source.Part;
import vn.graphplatform.ingest.datasource.application.DatasourceService;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.format.SourceRow;

/**
 * Đọc nguồn theo từng đợt và ghi vào đồ thị. Mỗi đợt là một giao dịch gồm cả dữ liệu lẫn chỗ đã đọc tới, nên dừng ở bất
 * cứ đâu, kể cả khi mất điện, chạy tiếp cũng không thiếu và không ghi hai lần.
 */
@Component
public class Importer {
    /** Mỗi luồng ghi ngần này dòng một lần. */
    private static final int ROWS = 1000;
    /** Chừa lại một nửa số nhân cho người đang dùng. */
    private static final int MOST_THREADS = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 8);

    private static final int CAREFUL = 8;
    /** Một đợt không chứa quá ngần này chữ, để các dòng dài không làm đầy bộ nhớ. */
    private static final long LETTERS = 16_000_000;

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /**
     * Một lượt đọc qua nguồn. Cạnh chỉ nối được những đỉnh đã có, mà đỉnh có thể nằm ở dòng phía sau, nên phải đọc hai
     * lượt: lượt đầu ghi đỉnh, lượt sau ghi cạnh.
     */
    enum Pass {
        VERTICES,
        EDGES,
        /** Nguồn không quay lại được thì ghi cả hai trong một lượt. */
        BOTH
    }

    /**
     * Đã nhập tới đâu, cất ngay trong đồ thị.
     *
     * @param source cấu hình của nguồn; đổi nguồn thì chỗ đánh dấu cũ không còn nghĩa
     * @param attempt mỗi lần bắt đầu chạy có một mã mới, để lần chạy cũ còn sót lại biết mình đã bị thay
     * @param from chỗ bắt đầu của lần chạy này
     * @param to chỗ lượt đầu đã đọc tới; lượt sau dừng đúng ở đó
     * @param at đã đọc tới đâu trong lượt hiện tại, null là nguồn không đánh dấu được hoặc chưa đọc gì
     * @param seen số dòng đã đọc trong lượt hiện tại
     * @param errors kích thước của file các dòng hỏng
     */
    public record State(
            long run,
            String source,
            String attempt,
            Pass pass,
            String from,
            String to,
            String at,
            long seen,
            long read,
            long failed,
            long vertices,
            long edges,
            long errors,
            boolean done) {
        static State fresh(long run, String source, Pass pass, String from) {
            return new State(run, source, null, pass, from, null, from, 0, 0, 0, 0, 0, 0, false);
        }

        /** Lần chạy khác nối tiếp phần còn dở, đếm lại từ không. */
        State handOver(long run) {
            return new State(run, source, null, pass, from, to, at, seen, 0, 0, 0, 0, 0, false);
        }

        State by(String attempt) {
            return new State(
                    run, source, attempt, pass, from, to, at, seen, read, failed, vertices, edges, errors, done);
        }

        State at(String position) {
            return new State(
                    run, source, attempt, pass, from, to, position, seen, read, failed, vertices, edges, errors, done);
        }

        /**
         * Sau khi ghi thêm một đợt.
         *
         * @param position đã đọc tới đâu
         * @param rows số dòng của đợt này
         * @param firstPass lượt sau đọc lại đúng những dòng cũ, nên số dòng đã đọc chỉ tính ở lượt đầu
         */
        State after(
                String position, int rows, boolean firstPass, int failedRows, List<Written> written, long errorSize) {
            return new State(
                    run,
                    source,
                    attempt,
                    pass,
                    from,
                    to,
                    position,
                    seen + rows,
                    read + (firstPass ? rows : 0),
                    failed + failedRows,
                    vertices + written.stream().mapToLong(Written::vertices).sum(),
                    edges + written.stream().mapToLong(Written::edges).sum(),
                    errorSize,
                    false);
        }

        State then(Pass pass) {
            return new State(
                    run, source, attempt, pass, from, at, from, 0, read, failed, vertices, edges, errors, false);
        }

        State finished() {
            return new State(
                    run,
                    source,
                    attempt,
                    pass,
                    from,
                    to,
                    to == null ? at : to,
                    seen,
                    read,
                    failed,
                    vertices,
                    edges,
                    errors,
                    true);
        }
    }

    /**
     * Một việc cần nhập.
     *
     * @param id chỗ đã đọc tới được cất theo số này, nên lần chạy sau của cùng một việc biết lần trước dừng ở đâu
     * @param mapping {@link Mapping} dạng JSON
     * @param onlyNew chỉ đọc phần mới thêm từ lần trước
     * @param live đọc mãi, có dữ liệu mới là ghi ngay
     */
    public record Work(long id, Graph graph, Datasource source, String mapping, boolean onlyNew, boolean live) {}

    /** Được gọi sau mỗi đợt. Ném lỗi ra từ đây thì việc nhập dừng lại, dữ liệu đã ghi vẫn đúng. */
    public interface Progress {
        void report(State state, int percent);
    }

    /** @param problems dòng hỏng → vì sao */
    private record Written(long vertices, long edges, Map<SourceRow, String> problems) {}

    /** Những gì một lần chạy cần biết. */
    private final class Run {
        private final Graph graph;
        private final Work work;
        private final Mapping mapping;
        private final Path errorPath;
        private final Progress progress;
        private State state;
        /** Các dòng đã hỏng ở lượt đầu, lượt sau không thử lại. */
        private Set<String> broken = Set.of();
        /**
         * Đợt sắp tới chia cho mấy luồng. Bắt đầu từ một rồi tăng gấp đôi, để ánh xạ sai thì biết ngay từ đợt nhỏ đầu
         * tiên.
         */
        private int threads = 1;
        /** Còn ngần này đợt phải coi hai dòng cùng trỏ tới một đỉnh là đụng nhau, vì vừa gặp những đỉnh chưa có. */
        private int careful;
        /** Số dòng hỏng tính từ lúc bắt đầu chạy. Việc chạy suốt thì đếm lại mỗi khi có dòng tốt. */
        private long failures;

        Run(Work work, long run, Progress progress) {
            this.work = work;
            this.graph = work.graph();
            this.mapping = datasources.read(work.mapping(), Mapping.class);
            this.errorPath = files.of(run);
            this.progress = progress;
        }

        void run(long run) {
            Datasource source = work.source();
            List<Pass> passes = passes(source.type());
            begin(source, run, passes);
            // Những dòng viết ra file rồi mà giao dịch chưa chốt thì bỏ đi, vì sắp được đọc lại.
            ErrorFile.cut(errorPath, state.errors());
            for (int i = passes.indexOf(state.pass()); i < passes.size() && !state.done(); i++) {
                boolean second = i > 0;
                if (state.pass() != passes.get(i)) {
                    mark(state.then(passes.get(i)));
                }
                // Chỗ của dòng chỉ đáng tin khi nguồn có thứ tự.
                if (second && state.to() != null) {
                    broken = ErrorFile.places(errorPath);
                }
                if (!second || state.read() > 0 || state.to() != null) {
                    pass(source, i, passes.size());
                }
            }
            if (!state.done()) {
                mark(state.finished());
            }
            progress.report(state, 100);
        }

        private List<Pass> passes(Source.Type type) {
            if (type == Source.Type.KAFKA) {
                return List.of(Pass.BOTH);
            }
            if (mapping.vertices().isEmpty()) {
                return List.of(Pass.EDGES);
            }
            return mapping.edges().isEmpty() ? List.of(Pass.VERTICES) : List.of(Pass.VERTICES, Pass.EDGES);
        }

        /** Xem lần trước dừng ở đâu rồi quyết định bắt đầu từ đâu. */
        private void begin(Datasource source, long run, List<Pass> passes) {
            String identity = source.id() + " " + source.config();
            state = graphs.write(graph, editor -> {
                // Schema có thể đã đổi từ lúc lưu, và người chạy có thể không được thấy hết các loại.
                mapping.validate(editor.schema());
                State old = parse(editor.holdNote(note()));
                if (old != null && (!old.source().equals(identity) || !passes.contains(old.pass()))) {
                    old = null;
                }
                State next;
                if (old == null) {
                    next = State.fresh(run, identity, passes.getFirst(), null);
                } else if (old.run() == run) {
                    next = old;
                } else if (!work.onlyNew() && !work.live()) {
                    next = State.fresh(run, identity, passes.getFirst(), null);
                } else {
                    next = old.done() ? State.fresh(run, identity, passes.getFirst(), old.at()) : old.handOver(run);
                }
                if (!next.done() && next.at() == null && (next.seen() > 0 || next.pass() != passes.getFirst())) {
                    check(
                            !mapping.adds(editor.schema()),
                            "Nguồn này không có khóa để đánh dấu chỗ đang đọc, mà ánh xạ có cộng dồn hoặc "
                                    + "tự sinh ID, nên chạy lại sẽ "
                                    + "tính hai lần những dòng đã nhập. Hãy chọn cột đánh dấu cho nguồn, "
                                    + "hoặc bắt đầu một lần chạy mới");
                    next = State.fresh(run, identity, passes.getFirst(), null);
                }
                next = next.by(UUID.randomUUID().toString());
                editor.note(note(), JSON.writeValueAsString(next));
                return next;
            });
        }

        private void pass(Datasource source, int index, int passes) {
            Part part = new Part(state.at(), state.to(), work.live(), "import-" + work.id());
            try (RowReader reader = datasources.open(source, part)) {
                if (reader.columns() != null) {
                    mapping.validateColumns(reader.columns());
                }
                // Nguồn "chỉ lấy tin mới" bắt đầu ở đâu là tùy lúc mở, nên phải nhớ ngay cả khi chưa có dòng nào.
                if (state.at() == null && reader.position() != null) {
                    mark(state.at(reader.position()));
                }
                ErrorFile errors = new ErrorFile(errorPath, reader.columns());
                try (errors) {
                    while (true) {
                        List<SourceRow> rows = take(reader, ROWS * threads);
                        if (!rows.isEmpty()) {
                            write(rows, reader.position(), errors);
                            reader.written();
                        }
                        progress.report(state, percent(reader.percent(), index, passes));
                        check(
                                failures <= mapping.maxErrors(),
                                "Dừng lại vì đã có %d dòng hỏng, quá mức cho phép là %d",
                                failures,
                                mapping.maxErrors());
                        if (rows.isEmpty() && !work.live()) {
                            return;
                        }
                    }
                }
            }
        }

        private void write(List<SourceRow> rows, String position, ErrorFile errors) {
            State before = state;
            int[] tries = new int[1];
            state = graphs.write(graph, editor -> {
                checkMine(before, parse(editor.holdNote(note())));
                List<Written> written = writeParts(editor, before, rows, tries[0]++);
                List<SourceRow> failed = failedRows(rows, written);
                // Giao dịch có thể chạy lại, nhưng lần nào cũng viết cùng nội dung vào cùng một chỗ của file.
                long errorSize = errors.write(before.errors(), failed);
                State next = before.after(position, rows.size(), first(), failed.size(), written, errorSize);
                editor.note(note(), JSON.writeValueAsString(next));
                return next;
            });
            careful = tries[0] > 1 ? CAREFUL : Math.max(0, careful - 1);
            threads = tries[0] > 2 ? 1 : Math.min(threads * 2, MOST_THREADS);
            long failed = state.failed() - before.failed();
            failures = work.live() && failed < rows.size() ? 0 : failures + failed;
        }

        /**
         * Phải làm lại thì có thể vì hai phần đụng nhau: lần thứ hai chia kỹ hơn, từ lần thứ ba thì chỉ dùng một luồng.
         *
         * @param tried giao dịch này đã phải làm lại mấy lần
         */
        private List<Written> writeParts(GraphWriteSession editor, State before, List<SourceRow> rows, int tried) {
            if (tried > 1) {
                return List.of(write(editor, rows));
            }
            Splitter splitter = new Splitter(
                    mapping,
                    editor.schema(),
                    before.pass() != Pass.EDGES,
                    before.pass() != Pass.VERTICES,
                    tried > 0 || careful > 0);
            List<List<SourceRow>> parts = splitter.split(rows, threads);
            return parts.size() == 1 ? List.of(write(editor, rows)) : editor.together(parts, this::write);
        }

        /** Các dòng không ghi được, theo đúng thứ tự trong nguồn, mỗi dòng kèm lý do. */
        private static List<SourceRow> failedRows(List<SourceRow> rows, List<Written> written) {
            Map<SourceRow, String> problems = new IdentityHashMap<>();
            written.forEach(one -> problems.putAll(one.problems()));
            return rows.stream()
                    .filter(problems::containsKey)
                    .map(row -> new SourceRow(row.place(), row.values(), problems.get(row)))
                    .toList();
        }

        /** Mỗi dòng được hết hoặc không được gì; dòng hỏng không làm hỏng các dòng khác. */
        private Written write(GraphWriteSession editor, List<SourceRow> rows) {
            RowWriter writer = new RowWriter(mapping, editor);
            Map<SourceRow, String> problems = new IdentityHashMap<>();
            long vertices = 0;
            long edges = 0;
            for (SourceRow sourceRow : rows) {
                if (!first() && (sourceRow.problem() != null || broken.contains(sourceRow.place()))) {
                    continue;
                }
                int[] now = new int[2];
                String problem = sourceRow.problem() != null
                        ? sourceRow.problem()
                        : editor.attempt(() -> {
                            if (state.pass() != Pass.EDGES) {
                                now[0] = writer.vertices(sourceRow);
                            }
                            if (state.pass() != Pass.VERTICES) {
                                now[1] = writer.edges(sourceRow);
                            }
                            if (first() && now[0] + now[1] == 0) {
                                throw bad("Dòng này để trống khóa nên không tạo ra đỉnh hay cạnh nào");
                            }
                        });
                if (problem != null) {
                    problems.put(sourceRow, problem);
                } else {
                    vertices += now[0];
                    edges += now[1];
                }
            }
            return new Written(vertices, edges, problems);
        }

        /** Đang ở lượt đọc đầu tiên. */
        private boolean first() {
            return state.pass() != Pass.EDGES || mapping.vertices().isEmpty();
        }

        /** Đổi lượt hoặc báo xong. */
        private void mark(State next) {
            State before = state;
            state = graphs.write(graph, editor -> {
                checkMine(before, parse(editor.holdNote(note())));
                editor.note(note(), JSON.writeValueAsString(next));
                return next;
            });
        }

        private int percent(int reader, int index, int passes) {
            // Lượt sau đọc đúng những dòng của lượt đầu, nên biết trước là có bao nhiêu.
            int now = reader;
            if (reader < 0 && index > 0) {
                now = (int) Math.min(100, state.seen() * 100 / Math.max(1, state.read()));
            }
            return now < 0 ? -1 : (index * 100 + now) / passes;
        }

        private String note() {
            return "import:" + work.id();
        }
    }

    private final GraphDataService graphs;
    private final DatasourceService datasources;
    private final ErrorFiles files;

    Importer(GraphDataService graphs, DatasourceService datasources, ErrorFiles files) {
        this.graphs = graphs;
        this.datasources = datasources;
        this.files = files;
    }

    /** Chạy tới khi hết nguồn, hoặc chạy mãi. Gọi lại với cùng số hiệu lần chạy thì làm tiếp phần còn dở. */
    public void run(Work work, long run, Progress progress) {
        new Run(work, run, progress).run(run);
    }

    private static State parse(String note) {
        return note == null ? null : JSON.readValue(note, State.class);
    }

    private static void checkMine(State mine, State now) {
        if (now == null) {
            throw conflict("Dữ liệu của đồ thị vừa bị xóa hoặc bị thay nên việc nhập dừng lại");
        }
        if (!mine.attempt().equals(now.attempt())) {
            throw conflict("Việc nhập này đã được chạy lại ở nơi khác");
        }
        if (!mine.equals(now)) {
            throw conflict("Dữ liệu của đồ thị vừa được khôi phục nên việc nhập dừng lại, hãy chạy tiếp từ chỗ đó");
        }
    }

    private static List<SourceRow> take(RowReader reader, int most) {
        List<SourceRow> rows = new ArrayList<>();
        long letters = 0;
        while (rows.size() < most && letters < LETTERS) {
            SourceRow sourceRow = reader.next();
            if (sourceRow == null) {
                break;
            }
            rows.add(sourceRow);
            for (Object value : sourceRow.values().values()) {
                letters += value instanceof String text ? text.length() : 16;
            }
        }
        return rows;
    }
}
