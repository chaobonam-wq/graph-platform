package vn.graphplatform.query.search;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.api.VertexSearch;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.shared.text.WordTokenizer;

/** Hỏi chỉ mục trước; chỉ mục không trả lời được thì dò từng đỉnh, nhưng có chừng mực. */
@Component
class NameSearch implements VertexSearch {
    private static final int SCANNED = 20_000;
    /** Mỗi lần hỏi chỉ mục chỉ xem ngần này đỉnh. */
    private static final int LOOK_AT = 100;

    private static final int NAMES = 10;
    private static final double EXACT = 1;

    /** Đỉnh khớp với một cái tên, và khớp tới mức nào. */
    private record Match(Vertex vertex, double score) {}

    /** Cách chấm các giá trị của một đỉnh với những chữ cần tìm, 0 là không khớp. */
    private interface Judge {
        double score(Collection<Object> values, String wanted);
    }

    /**
     * Những gì người dùng đã nhập cho đỉnh này. Kết quả tính toán không được tính là khớp: thuật toán chia nhóm gọi
     * nhóm bằng tên một thành viên, nên tìm tên người đó sẽ ra cả nhóm.
     */
    private static Collection<Object> entered(VertexLabel label, Vertex vertex) {
        return vertex.properties().entrySet().stream()
                .filter(property -> label.property(property.getKey()).isPresent())
                .map(Map.Entry::getValue)
                .toList();
    }

    @Override
    public Found named(LimitedGraphSession view, Collection<String> names, int limit) {
        List<VertexLabel> labels = view.schema().vertexLabels();
        Map<String, Map<Object, Match>> found = new LinkedHashMap<>();
        names.stream()
                .map(String::strip)
                .filter(name -> !WordTokenizer.of(name).isEmpty())
                .distinct()
                .limit(NAMES)
                .forEach(name -> found.put(name, new HashMap<>()));
        found.forEach((name, matches) -> ask(view, labels, name, matches, NameSearch::sameWords));
        Map<String, Map<Object, Match>> unsure = new HashMap<>(found);
        unsure.values().removeIf(matches -> matches.values().stream().anyMatch(match -> match.score() >= EXACT));
        boolean complete = unsure.isEmpty() || scan(view, labels, unsure, NameSearch::sameWords);
        // Lần lượt lấy đỉnh khớp nhất của từng tên, để một tên có quá nhiều đỉnh khớp không chiếm hết chỗ.
        List<List<Vertex>> ranked =
                found.values().stream().map(NameSearch::best).toList();
        Map<Object, Vertex> chosen = new LinkedHashMap<>();
        for (int rank = 0; chosen.size() < limit; rank++) {
            int now = rank;
            List<Vertex> next = ranked.stream()
                    .filter(list -> list.size() > now)
                    .map(list -> list.get(now))
                    .toList();
            if (next.isEmpty()) {
                break;
            }
            for (Vertex vertex : next) {
                if (chosen.size() < limit) {
                    chosen.putIfAbsent(vertex.id(), vertex);
                }
            }
        }
        return new Found(List.copyOf(chosen.values()), complete);
    }

    @Override
    public Found typed(LimitedGraphSession view, String text, String label, int limit) {
        String wanted = text.strip();
        if (WordTokenizer.of(wanted).isEmpty()) {
            return new Found(List.of(), true);
        }
        List<VertexLabel> labels = label == null
                ? view.schema().vertexLabels()
                : List.of(view.schema().vertexLabel(label));
        Map<Object, Match> matches = new HashMap<>();
        ask(view, labels, wanted, matches, NameSearch::startOfWords);
        // Chỉ mục chỉ biết từ trọn vẹn, nên vẫn phải dò để ra những đỉnh khớp với từ gõ dở.
        boolean complete = scan(view, labels, Map.of(wanted, matches), NameSearch::startOfWords);
        return new Found(best(matches).stream().limit(limit).toList(), complete);
    }

    @Override
    public Map<String, List<Vertex>> called(LimitedGraphSession view, VertexLabel label, Collection<String> names) {
        String field = label.nameField().orElseThrow();
        Map<String, Map<Object, Vertex>> found = new HashMap<>();
        for (String name : names) {
            for (Condition condition : shortcuts(label, name)) {
                try (Stream<Vertex> vertices = view.vertices(Search.label(label.name(), condition))) {
                    vertices.limit(LOOK_AT)
                            .filter(vertex -> spoken(label, field, vertex).anyMatch(name::equalsIgnoreCase))
                            .forEach(vertex -> addTo(found, name, vertex));
                }
            }
        }
        if (label.propertyIndexes().stream()
                .noneMatch(index ->
                        index.status() == Status.CREATED && index.fields().equals(List.of(field)))) {
            Map<String, List<String>> wanted =
                    names.stream().collect(Collectors.groupingBy(name -> name.toLowerCase(Locale.ROOT)));
            try (Stream<Vertex> vertices = view.vertices(Search.label(label.name()))) {
                vertices.limit(SCANNED)
                        .forEach(vertex -> spoken(label, field, vertex)
                                .flatMap(text -> wanted.getOrDefault(text.toLowerCase(Locale.ROOT), List.of()).stream())
                                .forEach(name -> addTo(found, name, vertex)));
            }
        }
        Map<String, List<Vertex>> called = new HashMap<>();
        found.forEach((name, vertices) -> called.put(name, List.copyOf(vertices.values())));
        return called;
    }

    private static void addTo(Map<String, Map<Object, Vertex>> found, String name, Vertex vertex) {
        found.computeIfAbsent(name, _ -> new LinkedHashMap<>()).put(vertex.id(), vertex);
    }

    @Override
    public Map<String, List<Named>> mentioned(LimitedGraphSession view, Collection<String> phrases) {
        Function<String, List<String>> matcher = Names.matcher(phrases);
        Map<String, Map<Object, Named>> found = new HashMap<>();
        phrases.forEach(phrase -> view.find(phrase).ifPresent(vertex -> keep(found, phrase, new Named(vertex, null))));
        // Loại ít đỉnh được dò trước, để một loại rất lớn không ăn hết phần của những loại nhỏ.
        int left = SCANNED;
        for (VertexLabel label : view.schema().vertexLabels().stream()
                .sorted(Comparator.comparingLong(
                        label -> view.estimate(label, List.of()).rows()))
                .toList()) {
            List<String> naming = Stream.concat(
                            label.displayFields().stream(),
                            label.primaryKeys().size() == 1 ? label.primaryKeys().stream() : Stream.empty())
                    .filter(property -> text(label, property))
                    .distinct()
                    .toList();
            if (naming.isEmpty()) {
                continue;
            }
            Consumer<Vertex> look = vertex -> keepMentioned(found, matcher, vertex, naming);
            boolean searchable = label.propertyIndexes().stream()
                    .anyMatch(index -> index.status() == Status.CREATED
                            && index.type() == Index.Type.SEARCH
                            && index.fields().getFirst().equals(naming.getFirst()));
            int most = left;
            int seen = searchable ? 0 : read(view, Search.label(label.name()), most, look);
            left -= seen;
            // Dò hết cả loại rồi thì khỏi hỏi chỉ mục.
            if (!searchable && seen < most) {
                continue;
            }
            phrases.forEach(phrase -> shortcuts(label, phrase)
                    .forEach(condition -> read(view, Search.label(label.name(), condition), LOOK_AT, look)));
        }
        Map<String, List<Named>> mentioned = new HashMap<>();
        found.forEach((phrase, vertices) -> mentioned.put(phrase, List.copyOf(vertices.values())));
        return mentioned;
    }

    private static void keep(Map<String, Map<Object, Named>> found, String phrase, Named named) {
        found.computeIfAbsent(phrase, _ -> new LinkedHashMap<>())
                .putIfAbsent(named.vertex().id(), named);
    }

    /** @param naming những thuộc tính giữ tên gọi của đỉnh */
    private static void keepMentioned(
            Map<String, Map<Object, Named>> found,
            Function<String, List<String>> matcher,
            Vertex vertex,
            List<String> naming) {
        for (String property : naming) {
            if (vertex.properties().get(property) instanceof String text) {
                matcher.apply(text).forEach(phrase -> keep(found, phrase, new Named(vertex, property)));
            }
        }
    }

    /** @return đã xem bao nhiêu đỉnh */
    private static int read(LimitedGraphSession view, Search search, int most, Consumer<Vertex> look) {
        int[] seen = {0};
        try (Stream<Vertex> vertices = view.vertices(search)) {
            vertices.limit(most).peek(_ -> seen[0]++).forEach(look);
        }
        return seen[0];
    }

    /** Những cách văn bản có thể gọi đỉnh này: tên, hoặc mã. */
    private static Stream<String> spoken(VertexLabel label, String field, Vertex vertex) {
        Stream<String> code = label.primaryKeys().size() == 1 ? label.primaryKeys().stream() : Stream.empty();
        return Stream.concat(Stream.of(field), code)
                .map(vertex.properties()::get)
                .filter(Objects::nonNull)
                .map(value -> String.valueOf(value).strip());
    }

    /** Tìm theo ID và theo chỉ mục, không phải đọc cả loại đỉnh. */
    private static void ask(
            LimitedGraphSession view, List<VertexLabel> labels, String name, Map<Object, Match> matches, Judge judge) {
        view.find(name)
                .filter(vertex -> labels.stream().anyMatch(label -> label.name().equals(vertex.label())))
                .ifPresent(vertex -> matches.put(vertex.id(), new Match(vertex, 2 * EXACT)));
        for (VertexLabel label : labels) {
            for (Condition condition : shortcuts(label, name)) {
                try (Stream<Vertex> vertices = view.vertices(Search.label(label.name(), condition))) {
                    vertices.limit(LOOK_AT)
                            .forEach(vertex -> keep(matches, vertex, judge.score(entered(label, vertex), name)));
                }
            }
        }
    }

    private static List<Condition> shortcuts(VertexLabel label, String name) {
        List<Condition> conditions = new ArrayList<>();
        if (label.idStrategy() == IdStrategy.PRIMARY_KEY
                && label.primaryKeys().size() == 1
                && text(label, label.primaryKeys().getFirst())) {
            conditions.add(new Condition(label.primaryKeys().getFirst(), Operator.EQ, name));
        }
        for (Index index : label.propertyIndexes()) {
            if (index.status() != Status.CREATED || !text(label, index.fields().getFirst())) {
                continue;
            }
            if (index.type() == Index.Type.SEARCH) {
                conditions.add(new Condition(index.fields().getFirst(), Operator.SEARCH, name));
            } else if (index.fields().size() == 1) {
                conditions.add(new Condition(index.fields().getFirst(), Operator.EQ, name));
            }
        }
        return conditions;
    }

    private static boolean text(VertexLabel label, String property) {
        return label.property(property)
                .filter(key -> key.single() && key.dataType() == DataType.TEXT)
                .isPresent();
    }

    /** Dò từng đỉnh, mỗi loại một phần đều nhau. Trả về false nếu còn đỉnh chưa xem. */
    private static boolean scan(
            LimitedGraphSession view, List<VertexLabel> labels, Map<String, Map<Object, Match>> wanted, Judge judge) {
        int each = SCANNED / Math.max(1, labels.size());
        boolean complete = true;
        for (VertexLabel label : labels) {
            int[] seen = {0};
            try (Stream<Vertex> vertices = view.vertices(Search.label(label.name()))) {
                vertices.limit(each + 1L).forEach(vertex -> {
                    if (++seen[0] > each) {
                        return;
                    }
                    Collection<Object> values = entered(label, vertex);
                    wanted.forEach((name, matches) -> keep(matches, vertex, judge.score(values, name)));
                });
            }
            complete &= seen[0] <= each;
        }
        return complete;
    }

    private static void keep(Map<Object, Match> matches, Vertex vertex, double score) {
        if (score > 0) {
            matches.merge(vertex.id(), new Match(vertex, score), (old, now) -> old.score() >= now.score() ? old : now);
        }
    }

    private static List<Vertex> best(Map<Object, Match> matches) {
        return matches.values().stream()
                .sorted(Comparator.comparingDouble(Match::score)
                        .reversed()
                        .thenComparing(match -> String.valueOf(match.vertex().id())))
                .map(Match::vertex)
                .toList();
    }

    /**
     * Giống từng chữ được 2, đủ các từ và không thừa từ nào được 1, càng thừa nhiều từ thì càng gần 0, thiếu từ thì
     * bằng 0.
     */
    private static double sameWords(Collection<Object> values, String name) {
        Set<String> wanted = WordTokenizer.of(name);
        double best = 0;
        for (Object value : values) {
            if (!(value instanceof String text)) {
                continue;
            }
            if (text.strip().equalsIgnoreCase(name)) {
                return 2 * EXACT;
            }
            Set<String> words = WordTokenizer.of(text);
            if (words.containsAll(wanted)) {
                best = Math.max(best, EXACT * wanted.size() / words.size());
            }
        }
        return best;
    }

    /**
     * Như {@link #sameWords}, nhưng mỗi từ chỉ cần là phần đầu của một từ, và tìm cả trong số. Khớp trọn từ vẫn đứng
     * trước.
     */
    private static double startOfWords(Collection<Object> values, String typed) {
        double best = sameWords(values, typed);
        if (best > 0) {
            return best;
        }
        Set<String> wanted = WordTokenizer.of(typed);
        for (Object value : values) {
            if (!(value instanceof String || value instanceof Number)) {
                continue;
            }
            Set<String> words = WordTokenizer.of(value);
            if (wanted.stream().allMatch(start -> words.stream().anyMatch(word -> word.startsWith(start)))) {
                best = Math.max(best, EXACT / 2 * wanted.size() / Math.max(wanted.size(), words.size()));
            }
        }
        return best;
    }
}
