package vn.graphplatform.ai.ask.domain;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.ai.ask.domain.LinkedQuestion.LinkedName;
import vn.graphplatform.query.api.VertexSearch.Named;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.shared.text.WordTokenizer;

/**
 * Câu hỏi chung về một hai cái tên, như "Nguyễn Thị Thu liên quan đến những gì" hay "anh An với chị Bình có quan hệ gì
 * không". Đã biết tên đó là đỉnh nào thì máy chủ tự viết được câu truy vấn theo mẫu: có ngay thay vì chờ mô hình, và
 * lúc nào cũng đúng cú pháp. Câu hỏi thêm một điều cụ thể thì xem {@link OneStepQuestion}.
 */
public final class GeneralQuestion {
    /** Những từ chỉ có nghĩa "cho xem người này, vật này". */
    private static final Set<String> SAYS_NOTHING = WordTokenizer.of("""
            liên quan hệ mối kết nối đến tới với cùng của về và giữa nhau những các mọi tất cả gì ai
            nào cái điều là có thế ra sao thông tin chi tiết
            cho tôi mình biết xem tìm kiếm hãy hỏi được""");
    /**
     * Chữ đứng ngay trước tên để gọi người hay vật đó. Đứng chỗ khác thì có nghĩa riêng: "em Lan" khác với "em của
     * Lan".
     */
    private static final List<String> TITLES = List.of(
            "ông",
            "bà",
            "anh",
            "chị",
            "em",
            "cô",
            "chú",
            "bác",
            "bạn",
            "người",
            "tên",
            "mã",
            "số",
            "công ty",
            "trường",
            "bệnh viện",
            "ngân hàng");
    /** "Có liên quan gì không?" vẫn là hỏi có gì, còn "không liên quan đến ai" thì là hỏi ngược lại. */
    private static final Pattern OR_NOT = Pattern.compile(
            " (?:hay )?kh[oô]ng(?: (?:[aạ]|nh[iỉ]|v[aậ]y|th[eế]))?[?!.… ]*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /** Tên trùng nhau quá nhiều cách viết thì chỉ lấy chừng này cách. */
    private static final int SPELLINGS = 10;

    private GeneralQuestion() {}

    /**
     * Câu Cypher trả lời được câu hỏi này. Rỗng nếu câu hỏi không chỉ hỏi chung, hoặc không nhắc tới tên nào có thật.
     */
    public static Optional<String> answer(LinkedQuestion question) {
        List<LinkedName> names = question.names();
        if (names.isEmpty() || names.size() > 2) {
            return Optional.empty();
        }
        if (!SAYS_NOTHING.containsAll(WordTokenizer.of(rest(question).replace(LinkedQuestion.GAP, " ")))) {
            return Optional.empty();
        }
        String first = place("a", names.getFirst().vertices());
        return Optional.of(
                names.size() == 1
                        ? "MATCH %s OPTIONAL MATCH (a)-[r]-(b) RETURN a, r, b LIMIT 100".formatted(first)
                        : "MATCH %s MATCH %s MATCH p = allShortestPaths((a)-[*..4]-(b)) RETURN p LIMIT 100"
                                .formatted(first, place("b", names.getLast().vertices())));
    }

    /** Phần còn lại của câu hỏi, đã bỏ chữ gọi đứng ngay trước tên và chữ "không" ở cuối câu. */
    static String rest(LinkedQuestion question) {
        Stream<String> kinds = question.names().stream()
                .flatMap(name -> name.vertices().stream())
                .flatMap(GeneralQuestion::kinds);
        String titles = Stream.concat(TITLES.stream(), kinds)
                .flatMap(title -> Stream.of(title, Names.bare(title)))
                .distinct()
                .map(Pattern::quote)
                .collect(Collectors.joining("|"));
        return OR_NOT.matcher(question.rest())
                .replaceFirst("")
                .replaceAll(
                        "(?iu)(?:(?<![\\p{L}\\p{M}])(?:" + titles + ") )*" + LinkedQuestion.GAP, LinkedQuestion.GAP);
    }

    /** Loại của đỉnh và thuộc tính giữ tên nó, đọc như lời nói: "số điện thoại 0912…". */
    private static Stream<String> kinds(Named named) {
        return Stream.of(named.vertex().label(), named.property() == null ? "id" : named.property())
                .map(kind -> kind.replace('_', ' '));
    }

    /**
     * Mẫu và điều kiện để tìm đúng những đỉnh này. Viết bằng tên cho dễ đọc; nhiều loại cùng có tên đó thì phải dùng
     * ID.
     */
    private static String place(String variable, List<Named> vertices) {
        return "(%s%s) WHERE %s"
                .formatted(
                        variable,
                        alike(vertices)
                                ? ":"
                                        + QuotedNames.quote(
                                                vertices.getFirst().vertex().label())
                                : "",
                        condition(variable, vertices));
    }

    /** Mọi đỉnh này cùng một loại và được gọi bằng cùng một thuộc tính. */
    static boolean alike(List<Named> vertices) {
        Named one = vertices.getFirst();
        return one.property() != null
                && vertices.stream()
                        .allMatch(named ->
                                named.vertex().label().equals(one.vertex().label())
                                        && one.property().equals(named.property()));
    }

    static String condition(String variable, List<Named> vertices) {
        boolean alike = alike(vertices);
        List<String> values = vertices.stream()
                .map(named -> alike ? named.name() : named.vertex().id())
                .distinct()
                .limit(SPELLINGS)
                .map(value -> value instanceof Long number ? number.toString() : QuotedNames.text(value.toString()))
                .toList();
        return "%s %s"
                .formatted(
                        alike
                                ? variable + "."
                                        + QuotedNames.quote(vertices.getFirst().property())
                                : "id(" + variable + ")",
                        values.size() == 1 ? "= " + values.getFirst() : "IN [" + String.join(", ", values) + "]");
    }
}
