package vn.graphplatform.ai.document.domain;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Cắt chữ thành từng đoạn. Cố không cắt giữa câu; hai đoạn liền nhau có chung vài câu, để ý nằm vắt qua chỗ cắt vẫn tìm
 * ra được.
 */
public final class TextSplitter {
    private static final int SIZE = 1_200;
    private static final int SHARED = 200;
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?…;:])\\s+|\\n");

    private TextSplitter() {}

    public static List<String> split(String text) {
        List<String> chunks = new ArrayList<>();
        Deque<String> open = new ArrayDeque<>();
        int length = 0;
        for (String sentence : sentences(text)) {
            if (length + sentence.length() > SIZE && !open.isEmpty()) {
                chunks.add(join(open));
                // Giữ lại vài câu cuối cho đoạn sau, miễn là còn đủ chỗ cho câu mới.
                while (!open.isEmpty() && (length > SHARED || length + sentence.length() > SIZE)) {
                    length -= open.removeFirst().length();
                }
            }
            open.addLast(sentence);
            length += sentence.length();
        }
        if (!open.isEmpty()) {
            chunks.add(join(open));
        }
        return chunks.stream().filter(chunk -> !chunk.isEmpty()).toList();
    }

    private static String join(Deque<String> sentences) {
        return String.join("", sentences).strip();
    }

    /** Từng câu, kèm khoảng trắng đứng sau nó. Câu dài quá một đoạn thì cắt ở chỗ có khoảng trắng. */
    private static List<String> sentences(String text) {
        List<String> all = new ArrayList<>();
        String tidy =
                text.replaceAll("[ \\t]+", " ").replaceAll(" ?\\n ?", "\n").replaceAll("\\n{3,}", "\n\n");
        var ends = SENTENCE_END.matcher(tidy);
        int from = 0;
        while (from < tidy.length()) {
            int to = ends.find(from) ? ends.end() : tidy.length();
            while (to - from > SIZE) {
                int space = tidy.lastIndexOf(' ', from + SIZE - 1);
                int cut = space > from ? space + 1 : from + SIZE;
                all.add(tidy.substring(from, cut));
                from = cut;
            }
            all.add(tidy.substring(from, to));
            from = to;
        }
        return all;
    }
}
