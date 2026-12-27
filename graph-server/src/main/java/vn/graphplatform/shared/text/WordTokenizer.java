package vn.graphplatform.shared.text;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import org.apache.lucene.analysis.LowerCaseFilter;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.miscellaneous.ASCIIFoldingFilter;
import org.apache.lucene.analysis.standard.StandardTokenizer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;

/** Tách chữ thành từ để tìm kiếm, không phân biệt hoa thường và dấu: gõ "nguyen" ra cả "Nguyễn". */
public final class WordTokenizer {
    private WordTokenizer() {}

    /** @param value chữ, hoặc nhiều chữ */
    public static Set<String> of(Object value) {
        String text = value instanceof Collection<?> items
                ? String.join("\n", items.stream().map(Object::toString).toList())
                : value.toString();
        // Cùng chữ "ễ" có thể là một ký tự hoặc ba ký tự ghép lại, nên đưa về một cách viết trước.
        String composed = Normalizer.normalize(text, Normalizer.Form.NFC);
        Set<String> words = new LinkedHashSet<>();
        StandardTokenizer tokenizer = new StandardTokenizer();
        tokenizer.setReader(new StringReader(composed));
        try (TokenStream tokens = new ASCIIFoldingFilter(new LowerCaseFilter(tokenizer))) {
            CharTermAttribute word = tokens.addAttribute(CharTermAttribute.class);
            tokens.reset();
            while (tokens.incrementToken()) {
                words.add(word.toString());
            }
            tokens.end();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return words;
    }
}
