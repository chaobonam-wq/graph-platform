package vn.graphplatform.schema.script;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.List;
import java.util.Map;
import vn.graphplatform.shared.error.DomainException;

/**
 * Một lần gọi trong câu lệnh schema, ví dụ {@code properties('tên', 'tuổi')}.
 *
 * @param args mỗi phần là String, Long hoặc Boolean
 * @param line dòng thứ mấy trong câu lệnh, để báo lỗi
 */
record ScriptCall(String name, List<Object> args, int line) {
    /** Đối số duy nhất, là một chuỗi. */
    String text() {
        List<String> texts = texts();
        check(texts.size() == 1, "%s() cần đúng một chuỗi", name);
        return texts.getFirst();
    }

    List<String> texts() {
        return args.stream().map(this::asText).toList();
    }

    private String asText(Object arg) {
        if (arg instanceof String text) {
            return text;
        }
        throw bad("%s() chỉ nhận chuỗi", name);
    }

    long number() {
        if (args.size() == 1 && args.getFirst() instanceof Long number) {
            return number;
        }
        throw bad("%s() cần đúng một số", name);
    }

    boolean flag() {
        if (args.size() == 1 && args.getFirst() instanceof Boolean flag) {
            return flag;
        }
        throw bad("%s() cần true hoặc false", name);
    }

    /** Đưa một mục của thông tin tự đặt vào {@code userData}. */
    void addTo(Map<String, Object> userData) {
        check(args.size() == 2 && args.getFirst() instanceof String, "%s() cần một tên và một giá trị", name);
        userData.put((String) args.getFirst(), args.getLast());
    }

    DomainException unknown() {
        return bad("không hiểu lệnh %s()", name);
    }
}
