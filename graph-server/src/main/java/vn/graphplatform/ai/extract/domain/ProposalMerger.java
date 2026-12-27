package vn.graphplatform.ai.extract.domain;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.ai.extract.domain.ExtractionResult.Entity;
import vn.graphplatform.ai.extract.domain.ExtractionResult.Relation;
import vn.graphplatform.ai.extract.domain.ExtractionResult.Value;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.text.WordTokenizer;

/** Gom những gì tìm thấy ở từng đoạn thành các mục đề xuất: cùng một đỉnh được nhắc nhiều lần thì chỉ thành một mục. */
public final class ProposalMerger {
    /**
     * Những gì đồ thị đã có.
     *
     * @param called tên loại đỉnh, rồi tên gọi, rồi mọi đỉnh mang tên đó
     * @param free tên loại đỉnh, rồi những mã còn trống nối tiếp các mã đã có. Không có loại nào không nhận ra được
     *     cách đặt mã
     */
    public record Known(Map<String, Map<String, List<Vertex>>> called, Map<String, List<String>> free) {
        public static final Known NOTHING = new Known(Map.of(), Map.of());

        private List<Vertex> called(VertexLabel label, String name) {
            return called.getOrDefault(label.name(), Map.of()).getOrDefault(name, List.of());
        }
    }

    /** Nhiều hơn nữa thì không ai duyệt nổi. */
    public static final int MOST = 2_000;
    /** Số thứ bị bỏ qua được kể tên. */
    private static final int SHOWN = 20;

    private static final Pattern VAGUE_DATE = Pattern.compile("\\d{4}(-\\d{1,2})?");
    private static final int LONGEST_NAME = 500;
    private static final int LONGEST_QUOTE = 500;

    private final long proposal;
    private final Schema schema;
    /** Ghi mục này xuống SQL và trả về bản có số hiệu. */
    private final UnaryOperator<ProposalItem> save;

    private final Map<Long, ProposalItem> items = new LinkedHashMap<>();
    /** Dấu hiệu nhận ra một mục → số hiệu của nó. */
    private final Map<String, Long> known = new HashMap<>();
    /** Những thứ mô hình trả về mà schema không có → số lần gặp. */
    private final Map<String, Integer> skipped = new TreeMap<>();
    /** Những ngày văn bản nói không đủ, như "tháng 6 năm 2027". */
    private final Set<String> vague = new LinkedHashSet<>();
    /** Những cạnh mà mô hình ghi tên loại vào chỗ của tên đỉnh. */
    private final Set<String> unclear = new LinkedHashSet<>();
    /** Những đỉnh mang mã do máy đặt: số hiệu của mục → mã. */
    private final Map<Long, String> numbered = new LinkedHashMap<>();

    /** @param old những mục đã có của đề xuất này, khi đọc tiếp các đoạn sau */
    public ProposalMerger(
            long proposal, Schema schema, Collection<ProposalItem> old, UnaryOperator<ProposalItem> save) {
        this.proposal = proposal;
        this.schema = schema;
        this.save = save;
        old.forEach(item -> {
            items.put(item.id(), item);
            if (item.isVertex()) {
                remember(item, item.name());
            } else {
                known.put(edgeKey(item.label(), item.sourceItem(), item.targetItem(), item.values()), item.id());
            }
        });
    }

    boolean full() {
        return items.size() >= MOST;
    }

    public Collection<ProposalItem> items() {
        return items.values();
    }

    /** Những thứ đã bỏ qua hoặc tự đặt, viết cho người duyệt đọc. Rỗng nếu không có gì đáng nói. */
    public Optional<String> notes() {
        List<String> notes = new ArrayList<>();
        if (!numbered.isEmpty()) {
            notes.add("Văn bản không nói mã nên máy đặt mã mới nối tiếp các mã đã có, bấm Sửa nếu muốn đổi: "
                    + numbered.entrySet().stream()
                            .limit(SHOWN)
                            .map(entry -> items.get(entry.getKey()).name() + " (" + entry.getValue() + ")")
                            .collect(Collectors.joining(", ")));
        }
        if (!skipped.isEmpty()) {
            notes.add("Bỏ qua vì cấu trúc đồ thị không có: "
                    + skipped.entrySet().stream()
                            .limit(SHOWN)
                            .map(entry ->
                                    entry.getKey() + (entry.getValue() > 1 ? " (" + entry.getValue() + " lần)" : ""))
                            .collect(Collectors.joining(", ")));
        }
        if (!vague.isEmpty()) {
            notes.add("Để trống vì văn bản không nói đủ ngày tháng năm: "
                    + vague.stream().limit(SHOWN).collect(Collectors.joining(", ")));
        }
        if (!unclear.isEmpty()) {
            notes.add("Bỏ qua vì không rõ nối ai với ai: "
                    + unclear.stream().limit(SHOWN).collect(Collectors.joining(", ")));
        }
        return notes.isEmpty() ? Optional.empty() : Optional.of(String.join(". ", notes));
    }

    /** Mọi cái tên được nhắc tới, viết đúng như lúc hỏi {@link Known}. */
    public static Set<String> names(Collection<ExtractionResult> found) {
        return found.stream()
                .flatMap(part -> Stream.concat(
                        list(part.entities()).stream().map(Entity::name),
                        list(part.relations()).stream()
                                .flatMap(relation -> Stream.of(relation.from(), relation.to())
                                        .filter(Objects::nonNull))))
                .filter(name -> !blank(name))
                .map(ProposalMerger::tidy)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public void add(ExtractionResult found, Known graph) {
        // Tên mà mô hình dùng trong riêng đoạn này → mục tương ứng. Tên này có thể khác với khóa chính.
        Map<String, Long> here = new HashMap<>();
        for (Entity entity : list(found.entities())) {
            if (blank(entity.name()) || full()) {
                continue;
            }
            Optional<VertexLabel> label = same(schema.vertexLabels(), VertexLabel::name, entity.label());
            if (label.isEmpty()) {
                skip("loại đỉnh", entity.label());
            } else if (!isLabel(label.get().name(), entity.name())) {
                here.put(
                        nameKey(label.get().name(), entity.name()),
                        vertex(
                                label.get(),
                                entity.name(),
                                values(label.get(), entity.name(), entity.values()),
                                entity.quote(),
                                graph));
            }
        }
        for (Relation relation : list(found.relations())) {
            if (blank(relation.from()) || blank(relation.to()) || full()) {
                continue;
            }
            Optional<EdgeLabel> label = same(
                    schema.edgeLabels().stream()
                            .filter(edge -> edge.edgelabelType() != EdgeLabel.Type.PARENT)
                            .toList(),
                    EdgeLabel::name,
                    relation.label());
            if (label.isEmpty()) {
                skip("loại cạnh", relation.label());
            } else {
                edge(label.get(), relation, here, graph);
            }
        }
    }

    private long vertex(VertexLabel label, String rawName, Map<String, Object> values, String quote, Known graph) {
        String name = tidy(rawName);
        if (label.nameField().isPresent()) {
            recognize(label, name, values, graph);
        }
        // Loại đỉnh chỉ có một khóa là chữ thì tên chính là khóa đó, mô hình hay quên ghi lại lần nữa.
        else if (label.idStrategy() == IdStrategy.PRIMARY_KEY
                && label.primaryKeys().size() == 1) {
            String key = label.primaryKeys().getFirst();
            if (label.property(key)
                    .filter(property -> property.single() && property.dataType() == DataType.TEXT)
                    .isPresent()) {
                values.putIfAbsent(key, name);
            }
        }
        Long same = known.get(identity(label, name, values));
        if (same == null) {
            // Cùng tên mà một bên chưa rõ khóa chính thì coi là một. Cả hai cùng rõ mà khác nhau thì đúng là hai người
            // trùng tên.
            Long namesake = known.get(nameKey(label.name(), name));
            if (namesake != null
                    && !(keyed(label, values)
                            && keyed(label, items.get(namesake).values())
                            && !numbered.containsKey(namesake))) {
                same = namesake;
            }
        }
        if (same == null) {
            return create(label, name, values, quote, graph);
        }
        ProposalItem item = items.get(same);
        // Văn bản nói ra mã thật thì mã máy đặt lúc trước phải nhường chỗ.
        if (keyed(label, values) && numbered.remove(same) != null) {
            Map<String, Object> rest = new LinkedHashMap<>(item.values());
            rest.keySet().removeAll(label.primaryKeys());
            item = item.with(item.name(), rest);
        }
        item = complete(item, values);
        remember(item, name);
        return item.id();
    }

    private long create(VertexLabel label, String name, Map<String, Object> values, String quote, Known graph) {
        // Trùng tên với người đã có thì có thể chính là người đó, nên không đặt mã mới mà để người duyệt nói rõ.
        String code = label.nameField().isEmpty()
                        || keyed(label, values)
                        || !graph.called(label, name).isEmpty()
                ? null
                : graph.free.getOrDefault(label.name(), List.of()).stream()
                        .filter(free -> !numbered.containsValue(free))
                        .findFirst()
                        .orElse(null);
        if (code != null) {
            values.put(label.primaryKeys().getFirst(), code);
        }
        ProposalItem item =
                put(ProposalItem.vertex(proposal, label.name(), title(label, name, values), values, quote(quote)));
        if (code != null) {
            numbered.put(item.id(), code);
        }
        remember(item, name);
        return item.id();
    }

    /** Đồ thị phân biệt bằng mã còn văn bản thường chỉ gọi tên. Có đúng một đỉnh mang tên đó thì lấy mã của nó. */
    private static void recognize(VertexLabel label, String name, Map<String, Object> values, Known graph) {
        String field = label.nameField().orElseThrow();
        List<Vertex> known =
                keyed(label, values) && !isName(label, name, values) ? List.of() : graph.called(label, name);
        if (known.size() == 1) {
            Map<String, Object> old = known.getFirst().properties();
            Stream.concat(label.primaryKeys().stream(), Stream.of(field))
                    .filter(old::containsKey)
                    .forEach(key -> values.put(key, Values.show(old.get(key))));
        } else {
            // Không biết mã thì mô hình hay chép luôn tên vào ô mã.
            if (isName(label, name, values)) {
                label.primaryKeys().forEach(values::remove);
            }
            values.putIfAbsent(field, name);
        }
    }

    /** Ô mã chỉ là cái tên được chép lại, chứ văn bản không nói mã là gì. */
    private static boolean isName(VertexLabel label, String name, Map<String, Object> values) {
        Object called = values.get(label.nameField().orElseThrow());
        return (called == null || plain(String.valueOf(called)).equals(plain(name)))
                && label.primaryKeys().stream()
                        .map(values::get)
                        .anyMatch(
                                key -> key != null && plain(String.valueOf(key)).equals(plain(name)));
    }

    private void edge(EdgeLabel label, Relation found, Map<String, Long> here, Known graph) {
        Optional<String> start = named(label, found.from(), found.quote(), here);
        Optional<String> end = named(label, found.to(), found.quote(), here);
        if (start.isEmpty() || end.isEmpty()) {
            unclear.add("%s («%s»)".formatted(label.name(), found.quote() == null ? "" : tidy(found.quote())));
            return;
        }
        Relation relation = new Relation(found.label(), start.get(), end.get(), found.values(), found.quote());
        Long source = find(label.sourceLabel(), relation.from(), here);
        Long target = find(label.targetLabel(), relation.to(), here);
        if (source == null && target == null) {
            // Mô hình hay viết ngược chiều. Hai đầu khác loại thì nhận ra được.
            Long from = find(label.sourceLabel(), relation.to(), here);
            Long to = find(label.targetLabel(), relation.from(), here);
            if (from != null && to != null) {
                source = from;
                target = to;
            }
        }
        // Nhắc tới một đỉnh mà quên kê ra thì vẫn biết được loại của nó, nhờ loại cạnh.
        if (source == null) {
            source = vertex(
                    schema.vertexLabel(label.sourceLabel()),
                    relation.from(),
                    new LinkedHashMap<>(),
                    relation.quote(),
                    graph);
        }
        if (target == null) {
            target = vertex(
                    schema.vertexLabel(label.targetLabel()),
                    relation.to(),
                    new LinkedHashMap<>(),
                    relation.quote(),
                    graph);
        }
        Map<String, Object> values = values(label, relation.from(), relation.values());
        String key = edgeKey(label.name(), source, target, values);
        Long same = known.get(key);
        if (same != null) {
            complete(items.get(same), values);
        } else {
            known.put(
                    key,
                    put(ProposalItem.edge(proposal, label.name(), source, target, values, quote(relation.quote())))
                            .id());
        }
    }

    /**
     * Mô hình nhỏ có khi ghi "công ty" thay cho tên công ty. Câu làm căn cứ nhắc tới đúng một công ty đã kê ra thì
     * chính là nó.
     */
    private Optional<String> named(EdgeLabel edge, String name, String quote, Map<String, Long> here) {
        Optional<String> label = Stream.of(edge.sourceLabel(), edge.targetLabel())
                .filter(end -> isLabel(end, name))
                .findFirst();
        if (label.isEmpty()) {
            return Optional.of(name);
        }
        String said = quote == null ? "" : plain(quote);
        List<String> meant = here.values().stream()
                .distinct()
                .map(items::get)
                .filter(item -> item.label().equals(label.get()) && said.contains(plain(item.name())))
                .map(ProposalItem::name)
                .toList();
        return meant.size() == 1 ? Optional.of(meant.getFirst()) : Optional.empty();
    }

    private static boolean isLabel(String label, String name) {
        return loose(label).equals(loose(name));
    }

    private Long find(String label, String name, Map<String, Long> here) {
        Long id = here.get(nameKey(label, name));
        return id != null ? id : known.get(nameKey(label, name));
    }

    private ProposalItem put(ProposalItem item) {
        ProposalItem saved = save.apply(item);
        items.put(saved.id(), saved);
        return saved;
    }

    private void remember(ProposalItem item, String name) {
        VertexLabel label =
                same(schema.vertexLabels(), VertexLabel::name, item.label()).orElse(null);
        if (label != null) {
            known.putIfAbsent(identity(label, item.name(), item.values()), item.id());
        }
        known.putIfAbsent(nameKey(item.label(), name), item.id());
        known.putIfAbsent(nameKey(item.label(), item.name()), item.id());
    }

    /**
     * Lần nhắc sau có thêm thuộc tính nào thì bổ sung; thuộc tính đã có thì giữ như lần đầu. Mục đã duyệt thì để yên.
     */
    private ProposalItem complete(ProposalItem old, Map<String, Object> values) {
        Map<String, Object> all = old.values();
        int before = all.size();
        values.forEach(all::putIfAbsent);
        if (!old.pending() || all.size() == before) {
            return old;
        }
        return put(old.with(old.isVertex() ? title(schema.vertexLabel(old.label()), old.name(), all) : "", all));
    }

    /** @param owner tên của đỉnh, hoặc của đỉnh nguồn, để nói cho người duyệt biết */
    private Map<String, Object> values(Label label, String owner, List<Value> found) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Value value : list(found)) {
            if (blank(value.name()) || blank(value.value())) {
                continue;
            }
            Optional<Property> property = same(label.properties(), Property::name, value.name());
            if (property.isEmpty()) {
                skip("thuộc tính", value.name());
                continue;
            }
            String text = value.value().strip();
            if (property.get().nullable()
                    && property.get().dataType() == DataType.DATE
                    && VAGUE_DATE.matcher(text).matches()) {
                vague.add("%s của %s (%s)".formatted(property.get().name(), tidy(owner), text));
                continue;
            }
            Object shown = shown(property.get(), text);
            if (shown != null) {
                values.putIfAbsent(property.get().name(), shown);
            }
        }
        return values;
    }

    /** Giá trị viết đúng kiểu của thuộc tính. Sai kiểu thì giữ nguyên chữ đã viết, người duyệt sẽ thấy và sửa. */
    public static Object shown(Property property, Object raw) {
        try {
            return Values.show(Values.parse(property, raw));
        } catch (DomainException e) {
            return raw;
        }
    }

    private void skip(String what, String name) {
        String shown = name == null ? "?" : tidy(name);
        skipped.merge(
                what + " '" + (shown.length() > 60 ? shown.substring(0, 60) + "…" : shown) + "'", 1, Integer::sum);
    }

    /** Loại đỉnh này đặt ID theo khóa chính, và đã biết mọi khóa. */
    private static boolean keyed(VertexLabel label, Map<String, Object> values) {
        return label.idStrategy() == IdStrategy.PRIMARY_KEY && values.keySet().containsAll(label.primaryKeys());
    }

    /** Tên của mục: tên gọi nếu loại này có, nếu không thì khóa chính khi đã đủ, vì đó là cái sẽ thành ID. */
    public static String title(VertexLabel label, String name, Map<String, Object> values) {
        Optional<Object> called = label.nameField().map(values::get);
        if (called.isPresent()) {
            return tidy(String.valueOf(called.get()));
        }
        return tidy(
                keyed(label, values)
                        ? label.primaryKeys().stream()
                                .map(key -> String.valueOf(values.get(key)))
                                .collect(Collectors.joining(", "))
                        : name);
    }

    private static String identity(VertexLabel label, String name, Map<String, Object> values) {
        return "id " + label.name() + "\u0001"
                + (keyed(label, values)
                        ? label.primaryKeys().stream()
                                .map(key -> plain(String.valueOf(values.get(key))))
                                .collect(Collectors.joining("\u0001"))
                        : "? " + plain(name));
    }

    private static String nameKey(String label, String name) {
        return "name " + label + "\u0001" + plain(name);
    }

    private String edgeKey(String labelName, long source, long target, Map<String, Object> values) {
        Optional<EdgeLabel> label = same(schema.edgeLabels(), EdgeLabel::name, labelName);
        List<String> sort = label.map(EdgeLabel::sortKeys).orElse(List.of()).stream()
                .map(key -> String.valueOf(values.get(key)))
                .toList();
        return "edge " + labelName + "\u0001" + source + "\u0001" + target + "\u0001" + String.join("\u0001", sort);
    }

    /**
     * Đúng từng chữ thì lấy; không thì chấp nhận khác hoa thường, dấu, và dấu gạch dưới, miễn là chỉ có một cái giống.
     */
    private static <T> Optional<T> same(List<T> all, Function<T, String> name, String wanted) {
        if (blank(wanted)) {
            return Optional.empty();
        }
        Optional<T> exact =
                all.stream().filter(item -> name.apply(item).equals(wanted)).findFirst();
        if (exact.isPresent()) {
            return exact;
        }
        String loose = loose(wanted);
        List<T> close = all.stream()
                .filter(item -> loose(name.apply(item)).equals(loose))
                .toList();
        return close.size() == 1 ? Optional.of(close.getFirst()) : Optional.empty();
    }

    private static String loose(String text) {
        return String.join("", new ArrayList<>(WordTokenizer.of(text.replace('_', ' '))));
    }

    private static String plain(String text) {
        return tidy(text).toLowerCase(Locale.ROOT);
    }

    private static String tidy(String text) {
        String tidy = Normalizer.normalize(text, Normalizer.Form.NFC)
                .replaceAll("\\s+", " ")
                .strip();
        return tidy.length() <= LONGEST_NAME ? tidy : tidy.substring(0, LONGEST_NAME);
    }

    private static String quote(String quote) {
        if (blank(quote)) {
            return null;
        }
        String text = quote.strip();
        return text.length() <= LONGEST_QUOTE ? text : text.substring(0, LONGEST_QUOTE) + "…";
    }

    private static boolean blank(String text) {
        return text == null || text.isBlank();
    }

    private static <T> List<T> list(List<T> items) {
        return items == null ? List.of() : items;
    }
}
