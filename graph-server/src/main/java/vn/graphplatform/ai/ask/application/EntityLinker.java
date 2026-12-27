package vn.graphplatform.ai.ask.application;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.graphplatform.ai.ask.domain.LinkedQuestion;
import vn.graphplatform.ai.ask.domain.LinkedQuestion.LinkedName;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.query.api.VertexSearch;
import vn.graphplatform.query.api.VertexSearch.Named;
import vn.graphplatform.shared.error.DomainException;

/**
 * Tìm xem câu hỏi nhắc tới đỉnh nào có thật (<i>Entity Linking</i>). Mô hình chỉ đọc chữ, nên thấy "nguyễn thị thu liên
 * quan đến những gì" thì không biết người được hỏi tên là Thu hay Thu Liên; còn đồ thị thì biết có ai tên như thế.
 */
@Component
public class EntityLinker {
    /** Tên dài nhất, tính bằng từ. */
    private static final int LONGEST = 8;
    /** Câu hỏi dài thì chỉ tìm tên trong chừng này từ đầu. */
    private static final int LOOK_AT = 40;
    /** Số ngắn hơn thì thường là số lượng hoặc năm, không phải mã. */
    private static final int SHORTEST_CODE = 5;

    private static final String INNER = "[\\p{L}\\p{M}\\p{N}]";
    private static final Pattern WORD = Pattern.compile(INNER + "(?:[^\\s,;:!?()\\[\\]{}\"'“”‘’…]*" + INNER + ")?");

    private record Span(int first, int last, int start, int end, String text) {}

    private final ExecutionService runner;
    private final VertexSearch vertices;

    EntityLinker(ExecutionService runner, VertexSearch vertices) {
        this.runner = runner;
        this.vertices = vertices;
    }

    /** Tìm bằng quyền của người đang hỏi, nên không lộ đỉnh nào họ không được xem. */
    LinkedQuestion in(Graph graph, String question) {
        String text =
                Normalizer.normalize(question, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ");
        List<Span> spans = spans(text);
        if (spans.isEmpty()) {
            return new LinkedQuestion(List.of(), text);
        }
        try {
            return chosen(
                    text,
                    spans,
                    runner.readNow(
                            graph,
                            "Tìm tên trong câu hỏi: " + text,
                            view -> vertices.mentioned(
                                    view, spans.stream().map(Span::text).collect(Collectors.toSet()))));
        } catch (DomainException e) {
            // Không tra được tên thì mô hình viết kém chính xác hơn, nhưng vẫn viết được.
            return new LinkedQuestion(List.of(), text);
        }
    }

    /** Mọi cụm từ liền nhau có thể là một cái tên, cụm dài đứng trước. */
    private static List<Span> spans(String text) {
        List<MatchResult> words = WORD.matcher(text).results().limit(LOOK_AT).toList();
        List<Span> spans = new ArrayList<>();
        for (int length = Math.min(LONGEST, words.size()); length > 0; length--) {
            for (int first = 0; first + length <= words.size(); first++) {
                int start = words.get(first).start();
                int end = words.get(first + length - 1).end();
                String span = text.substring(start, end);
                if (span.length() >= SHORTEST_CODE || !span.chars().allMatch(Character::isDigit)) {
                    spans.add(new Span(first, first + length - 1, start, end, span));
                }
            }
        }
        return spans;
    }

    /** Cụm dài được nhận trước: có cả "Thu" lẫn "Thu Hà" thì "Thu Hà" mới là tên người hỏi muốn nói. */
    private static LinkedQuestion chosen(String text, List<Span> spans, Map<String, List<Named>> mentioned) {
        BitSet taken = new BitSet();
        Map<Integer, Span> chosen = new TreeMap<>();
        for (Span span : spans) {
            if (!taken.get(span.first(), span.last() + 1).isEmpty()
                    || !sure(span, mentioned.getOrDefault(span.text(), List.of()))) {
                continue;
            }
            taken.set(span.first(), span.last() + 1);
            chosen.put(span.first(), span);
        }
        StringBuilder rest = new StringBuilder();
        int copied = 0;
        for (Span span : chosen.values()) {
            rest.append(text, copied, span.start()).append(LinkedQuestion.GAP);
            copied = span.end();
        }
        return new LinkedQuestion(
                chosen.values().stream()
                        .map(span -> new LinkedName(span.text(), mentioned.get(span.text())))
                        .toList(),
                rest.append(text.substring(copied)).toString());
    }

    /**
     * Một từ đứng riêng thì phải viết y như trong dữ liệu mới chắc là tên: "liên" trong "liên quan" không phải là người
     * tên Liên.
     */
    private static boolean sure(Span span, List<Named> found) {
        return !found.isEmpty()
                && (span.first() < span.last()
                        || span.text().chars().anyMatch(Character::isDigit)
                        || found.stream().anyMatch(named -> span.text().equals(named.name())));
    }
}
