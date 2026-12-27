package vn.graphplatform.query.cypher.operator;

import vn.graphplatform.query.cypher.value.Row;

/** Nơi nhận các dòng mà mệnh đề phía trước đưa ra. Mỗi mệnh đề là một nơi nhận, nối thành chuỗi. */
public interface RowConsumer {
    /** Trả về false khi không cần thêm dòng nào nữa. */
    boolean row(Row row);

    /** Báo là đã hết dòng. Sau đó nơi nhận phải trở về như lúc đầu, vì {@code CALL { … }} dùng lại nó cho lượt sau. */
    default void end() {}
}
