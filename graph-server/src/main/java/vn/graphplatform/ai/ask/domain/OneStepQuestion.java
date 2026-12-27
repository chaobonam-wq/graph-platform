package vn.graphplatform.ai.ask.domain;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.query.api.VertexSearch.Named;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.shared.text.Names;

/**
 * Câu hỏi đi đúng một bước từ một cái tên có thật: "Nguyễn Thị Thu làm việc ở đâu", "ai làm ở Công ty Đất Lành",
 * "Nguyễn Thị Thu bao nhiêu tuổi". Khi mọi chữ còn lại trong câu đều khớp với đúng một loại cạnh hoặc một thuộc tính
 * thì máy chủ tự viết câu truy vấn theo mẫu (<i>Template-based Question Answering</i>). Còn thừa dù chỉ một chữ không
 * hiểu thì nhường cho mô hình, vì trả lời nhầm tệ hơn trả lời chậm.
 */
public final class OneStepQuestion {
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}\\p{N}]+");
    /** Chữ để hỏi và để nối câu, không cho biết đang hỏi về điều gì. */
    private static final List<String> ASKING = words("""
            ai gì nào đâu ở tại trong là có những các mọi tất cả cho tôi mình biết xem tìm kiếm
            hãy hỏi của về đang với cùng và người ạ nhỉ vậy""");

    private static final List<String> HOW_MANY = words("bao nhiêu mấy");
    /** "Ai quen Lan" thì Lan là người được quen. */
    private static final Pattern WHO_FIRST = Pattern.compile("(?:nhung |cac |co )*(?:ai|nguoi nao|nhung nguoi nao) .*");

    private final Label label;
    private final String condition;
    private final String rest;
    private final Set<String> asked;
    private final Function<String, List<String>> typed;
    private final boolean howMany;

    private OneStepQuestion(LinkedQuestion question, Label label) {
        this.label = label;
        this.condition =
                GeneralQuestion.condition("a", question.names().getFirst().vertices());
        this.rest = GeneralQuestion.rest(question);
        List<String> words = words(rest);
        this.typed = Names.matcher(Set.copyOf(words));
        this.howMany =
                words.containsAll(matching(HOW_MANY)) && !matching(HOW_MANY).isEmpty();
        this.asked = new HashSet<>(words);
        asked.removeAll(matching(ASKING));
        asked.removeAll(matching(HOW_MANY));
    }

    /** Câu Cypher trả lời được câu hỏi này. Rỗng nếu còn điều gì chưa chắc. */
    public static Optional<String> answer(LinkedQuestion question, Schema schema) {
        if (question.names().size() != 1) {
            return Optional.empty();
        }
        List<Named> vertices = question.names().getFirst().vertices();
        if (!GeneralQuestion.alike(vertices)) {
            return Optional.empty();
        }
        OneStepQuestion one = new OneStepQuestion(
                question, schema.vertexLabel(vertices.getFirst().vertex().label()));
        if (one.asked.isEmpty()) {
            return Optional.empty();
        }
        List<String> answers = Stream.concat(
                        schema.edgeLabels().stream().flatMap(edge -> one.along(edge, schema).stream()),
                        one.label.properties().stream()
                                .flatMap(property ->
                                        one.about(property, vertices.getFirst().property()).stream()))
                .toList();
        return answers.size() == 1 ? Optional.of(answers.getFirst()) : Optional.empty();
    }

    /** Đi theo loại cạnh này thì có trả lời được không. */
    private Optional<String> along(EdgeLabel edge, Schema schema) {
        boolean out = label.name().equals(edge.sourceLabel());
        boolean in = label.name().equals(edge.targetLabel());
        if (edge.edgelabelType() == EdgeLabel.Type.PARENT || !out && !in) {
            return Optional.empty();
        }
        Label other = schema.vertexLabel(out ? edge.targetLabel() : edge.sourceLabel());
        List<String> name = words(edge.name());
        name.removeAll(ASKING);
        name.removeAll(words(label.name()));
        Set<String> understood = new HashSet<>(matching(words(other.name())));
        // Chỉ nhắc tới loại đỉnh ở đầu kia mà có nhiều loại cạnh tới đó thì chưa biết là cạnh nào.
        boolean only = schema.edgeLabels().stream()
                        .filter(each -> ends(each).equals(ends(edge)))
                        .count()
                == 1;
        boolean clear = only
                && understood.containsAll(asked)
                && !matching(words(other.name())).isEmpty();
        clear |= half(name, understood);
        for (Property property : edge.properties()) {
            clear |= half(words(property.name()), understood);
        }
        // "Đi đâu" mà cạnh lại chỉ từ chuyến đi tới người thì phải đi tiếp một bước nữa mới tới nơi.
        if (!clear
                || !understood.containsAll(asked)
                || !out && !matching(List.of("đâu")).isEmpty()) {
            return Optional.empty();
        }
        boolean first = Names.bare(rest).strip().startsWith(LinkedQuestion.GAP);
        // "Sao Mai làm gì" hỏi việc của Sao Mai, không phải hỏi ai làm ở đó. Muốn hỏi ngược chiều cạnh thì câu phải
        // nhắc tới đầu bên kia.
        if (!out
                && first
                && matching(List.of("ai")).isEmpty()
                && matching(words(other.name())).isEmpty()) {
            return Optional.empty();
        }
        if (out && in) {
            // Hai đầu cùng một loại thì chỉ còn thứ tự trong câu cho biết ai với ai.
            if (!first && !WHO_FIRST.matcher(Names.bare(rest).strip()).matches()) {
                return Optional.empty();
            }
            out = first;
        }
        String arrow = "-[r:" + QuotedNames.quote(edge.name()) + "]-";
        return Optional.of("MATCH (a:%s)%s(b:%s) WHERE %s RETURN %s"
                .formatted(
                        QuotedNames.quote(label.name()),
                        out ? arrow + ">" : "<" + arrow,
                        QuotedNames.quote(other.name()),
                        condition,
                        howMany ? "count(DISTINCT b) AS số_lượng" : "a, r, b LIMIT 100"));
    }

    private static Set<String> ends(EdgeLabel edge) {
        return new HashSet<>(Arrays.asList(edge.sourceLabel(), edge.targetLabel()));
    }

    /** Hỏi một thuộc tính của chính đỉnh đó. */
    private Optional<String> about(Property property, String name) {
        Set<String> understood = new HashSet<>();
        if (property.name().equals(name)
                || !half(words(property.name()), understood)
                || !understood.containsAll(asked)) {
            return Optional.empty();
        }
        return Optional.of("MATCH (a:%s) WHERE %s RETURN a.%s, a.%s LIMIT 100"
                .formatted(
                        QuotedNames.quote(label.name()),
                        condition,
                        QuotedNames.quote(name),
                        QuotedNames.quote(property.name())));
    }

    /**
     * Người hỏi có nhắc tới ít nhất một nửa số chữ của tên này không. Những chữ đã nhắc được thêm vào
     * {@code understood}.
     */
    private boolean half(List<String> name, Set<String> understood) {
        long said = name.stream().filter(word -> !typed.apply(word).isEmpty()).count();
        if (said == 0 || 2 * said < name.size()) {
            return false;
        }
        understood.addAll(matching(name));
        return true;
    }

    /** Những chữ người hỏi đã gõ mà khớp với một trong các chữ này. Gõ không dấu thì dấu nào cũng khớp. */
    private Set<String> matching(Collection<String> words) {
        return words.stream().flatMap(word -> typed.apply(word).stream()).collect(Collectors.toSet());
    }

    private static List<String> words(String text) {
        return WORD.matcher(text.replace('_', ' '))
                .results()
                .map(MatchResult::group)
                .collect(Collectors.toList());
    }
}
