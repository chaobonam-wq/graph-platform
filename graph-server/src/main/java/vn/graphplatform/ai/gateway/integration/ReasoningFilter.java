package vn.graphplatform.ai.gateway.integration;

/** Bỏ phần suy nghĩ mà vài mô hình viết ra trước câu trả lời, trong cặp {@code <think>} và {@code </think>}. */
final class ReasoningFilter {
    private static final String OPEN = "<think>";
    private static final String CLOSE = "</think>";

    /** Những chữ đã nhận mà chưa biết là suy nghĩ hay câu trả lời. */
    private final StringBuilder held = new StringBuilder();

    private boolean thinking;
    private boolean passed;

    /** Nhận phần chữ tiếp theo, trả về phần thuộc về câu trả lời. */
    String pass(String text) {
        if (text == null) {
            return "";
        }
        if (passed) {
            return text;
        }
        held.append(text);
        if (!thinking) {
            String start = held.toString().stripLeading();
            // Mới có vài chữ đầu của "<think>" thì phải đợi thêm.
            if (start.length() < OPEN.length() && OPEN.startsWith(start)) {
                return "";
            }
            if (!start.startsWith(OPEN)) {
                passed = true;
                return start;
            }
            thinking = true;
        }
        int end = held.indexOf(CLOSE);
        if (end < 0) {
            // Chỉ cần giữ đoạn cuối, đủ để nhận ra dấu đóng bị cắt làm đôi.
            if (held.length() > CLOSE.length()) {
                held.delete(0, held.length() - CLOSE.length());
            }
            return "";
        }
        passed = true;
        return held.substring(end + CLOSE.length()).stripLeading();
    }
}
