package vn.graphplatform.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Tạo nhanh tài khoản và quyền cho kiểm thử. Chạy lại thì thay quyền cũ. */
@Component
public class People {
    private final JdbcClient sql;

    People(JdbcClient sql) {
        this.sql = sql;
    }

    /** Có tài khoản nhưng chưa có mặt ở không gian nào. */
    public long account(String username) {
        List<Long> known = sql.sql("select id from account where username = ?")
                .param(username)
                .query(Long.class)
                .list();
        if (!known.isEmpty()) {
            return known.getFirst();
        }
        sql.sql("insert into account (username, password, nickname, super_admin, created_at) "
                        + "values (?, '{noop}mat-khau-thu', ?, false, current_timestamp)")
                .param(username)
                .param(username)
                .update();
        return account(username);
    }

    /** Gửi yêu cầu với tư cách người này, như thể họ đã đăng nhập. */
    public RequestPostProcessor as(String username) {
        String stamp = sql.sql("select stamp from account where username = ?")
                .param(username)
                .query(String.class)
                .optional()
                .orElse("");
        return request -> {
            request.getSession().setAttribute("stamp", stamp);
            return user(username).postProcessRequest(request);
        };
    }

    /** @param role tên vai trò có sẵn trong không gian, null là quản trị không gian */
    public void add(String username, String space, String role) {
        long account = account(username);
        sql.sql("delete from member where account_id = ? and space = ?")
                .param(account)
                .param(space)
                .update();
        sql.sql("insert into member (space, account_id, admin) values (?, ?, ?)")
                .param(space)
                .param(account)
                .param(role == null)
                .update();
        if (role == null) {
            return;
        }
        sql.sql("insert into member_role (member_id, role_id) select m.id, r.id from member m join "
                        + "role r on r.space = m.space "
                        + "where m.account_id = ? and m.space = ? and r.name = ?")
                .param(account)
                .param(space)
                .param(role)
                .update();
    }

    /** Cho người đã ở trong không gian thêm một vai trò. */
    public void also(String username, String space, String role) {
        sql.sql("insert into member_role (member_id, role_id) select m.id, r.id from member m join "
                        + "role r on r.space = m.space "
                        + "where m.account_id = ? and m.space = ? and r.name = ?")
                .param(account(username))
                .param(space)
                .param(role)
                .update();
    }

    /**
     * Một người chỉ được đọc và chạy truy vấn trên vài loại của một đồ thị.
     *
     * @param vertexLabels dạng danh sách JSON, null là mọi loại
     */
    public void limit(
            String username, String space, String graph, String rights, String vertexLabels, String edgeLabels) {
        String role = username + " " + graph;
        sql.sql("delete from role where space = ? and name = ?")
                .param(space)
                .param(role)
                .update();
        sql.sql("insert into role (space, name, description) values (?, ?, '')")
                .param(space)
                .param(role)
                .update();
        sql.sql("insert into role_grant (role_id, graph, can_write, can_delete, can_execute, "
                        + "vertex_labels, edge_labels) "
                        + "select id, ?, ?, ?, ?, ?, ? from role where space = ? and name = ?")
                .param(graph)
                .param(rights.contains("w"))
                .param(rights.contains("d"))
                .param(rights.contains("x"))
                .param(vertexLabels)
                .param(edgeLabels)
                .param(space)
                .param(role)
                .update();
        add(username, space, role);
    }

    /** Giấu thêm vài thuộc tính khỏi người đã được {@link #limit}. @param properties dạng danh sách JSON */
    public void hide(String username, String space, String graph, String properties) {
        sql.sql("update role_grant set hidden_properties = ? where role_id = (select id from role "
                        + "where space = ? and name = ?)")
                .param(properties)
                .param(space)
                .param(username + " " + graph)
                .update();
    }
}
