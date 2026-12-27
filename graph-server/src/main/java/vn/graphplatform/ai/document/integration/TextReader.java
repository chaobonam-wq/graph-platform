package vn.graphplatform.ai.document.integration;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;

/** Lấy phần chữ của một file: PDF, Word (.docx), hoặc file chữ thường như .txt, .md, .csv. */
public final class TextReader {
    private static final int LONGEST = 5_000_000;
    /** Một file nén nhỏ có thể bung ra rất lớn, nên phải dừng ở đây. */
    private static final int UNZIPPED = 100 << 20;

    private static final String WORD = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    private TextReader() {}

    public static String read(byte[] file) {
        check(file.length > 0, "File trống");
        // Cùng chữ "ễ" có thể là một ký tự hoặc ba ký tự ghép lại, nên đưa về một cách viết.
        String text = Normalizer.normalize(readRaw(file), Normalizer.Form.NFC)
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace('\u00a0', ' ')
                .replace("\0", "")
                .strip();
        check(!text.isEmpty(), "File không có chữ nào. Nếu là bản chụp hoặc ảnh thì cần nhận dạng chữ trước");
        check(text.length() <= LONGEST, "File có hơn %,d chữ, hãy tách ra thành nhiều file", LONGEST);
        return text;
    }

    /** Nhìn vào nội dung chứ không tin phần đuôi của tên file. */
    private static String readRaw(byte[] file) {
        if (starts(file, "%PDF")) {
            return pdf(file);
        }
        if (starts(file, "PK\3\4")) {
            return word(file);
        }
        return plain(file);
    }

    private static boolean starts(byte[] file, String mark) {
        if (file.length < mark.length()) {
            return false;
        }
        for (int i = 0; i < mark.length(); i++) {
            if ((file[i] & 0xff) != mark.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private static String plain(byte[] file) {
        check(!starts(file, "\u00d0\u00cf"), "Không đọc được file Word kiểu cũ (.doc), hãy lưu lại thành .docx");
        Charset charset = StandardCharsets.UTF_8;
        if (file.length > 1 && (file[0] & 0xff) == 0xff && (file[1] & 0xff) == 0xfe
                || file.length > 1 && (file[0] & 0xff) == 0xfe && (file[1] & 0xff) == 0xff) {
            charset = StandardCharsets.UTF_16;
        }
        try {
            String text = charset.newDecoder().decode(ByteBuffer.wrap(file)).toString();
            check(text.indexOf('\0') < 0, "Chỉ đọc được file PDF, Word (.docx) và file chữ như .txt, .md, .csv");
            return text.startsWith("\ufeff") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw bad("Chỉ đọc được file PDF, Word (.docx) và file chữ viết bằng bảng mã UTF-8");
        }
    }

    private static String pdf(byte[] file) {
        try (PDDocument document = Loader.loadPDF(file)) {
            return new PDFTextStripper().getText(document);
        } catch (InvalidPasswordException e) {
            throw bad("File PDF này có mật khẩu, hãy bỏ mật khẩu rồi tải lên lại");
        } catch (IOException | RuntimeException e) {
            throw bad("Không đọc được file PDF này, có thể file bị hỏng");
        }
    }

    /** File .docx là một file zip, phần chữ nằm ở word/document.xml. */
    private static String word(byte[] file) {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(file))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                if (!entry.getName().equals("word/document.xml")) {
                    continue;
                }
                byte[] content = zip.readNBytes(UNZIPPED + 1);
                check(content.length <= UNZIPPED, "File Word này quá lớn");
                return paragraphs(new ByteArrayInputStream(content));
            }
        } catch (IOException | XMLStreamException e) {
            throw bad("Không đọc được file Word này, có thể file bị hỏng");
        }
        throw bad("Chỉ đọc được file PDF, Word (.docx) và file chữ như .txt, .md, .csv");
    }

    private static String paragraphs(InputStream xml) throws XMLStreamException {
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        // Không cho file tải lên bắt máy chủ đọc file khác hay mở địa chỉ khác.
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        XMLStreamReader reader = factory.createXMLStreamReader(xml);
        StringBuilder text = new StringBuilder();
        boolean inText = false;
        while (reader.hasNext()) {
            int event = reader.next();
            if (event == XMLStreamConstants.CHARACTERS || event == XMLStreamConstants.CDATA) {
                if (inText) {
                    text.append(reader.getText());
                }
                continue;
            }
            if (event != XMLStreamConstants.START_ELEMENT && event != XMLStreamConstants.END_ELEMENT
                    || !WORD.equals(reader.getNamespaceURI())) {
                continue;
            }
            boolean start = event == XMLStreamConstants.START_ELEMENT;
            switch (reader.getLocalName()) {
                case "t" -> inText = start;
                case "tab" -> text.append(start ? "\t" : "");
                case "br", "cr" -> text.append(start ? "\n" : "");
                // Trong bảng, mỗi ô cũng là một đoạn văn; các ô của một dòng thì để cách nhau bằng dấu gạch.
                case "tc" -> {
                    if (!start && text.length() > 0 && text.charAt(text.length() - 1) == '\n') {
                        text.setLength(text.length() - 1);
                    }
                    if (!start) {
                        text.append(" | ");
                    }
                }
                case "p", "tr" -> text.append(start ? "" : "\n");
                default -> {}
            }
        }
        return text.toString();
    }
}
