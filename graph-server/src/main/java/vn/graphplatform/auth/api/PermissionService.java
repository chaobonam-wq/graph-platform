package vn.graphplatform.auth.api;

import java.util.Set;
import vn.graphplatform.auth.model.Access;
import vn.graphplatform.auth.model.SpaceAccess;

/** Người hiện tại được làm gì. Đổi quyền là có tác dụng ngay, kể cả với phiên đang mở và tác vụ đang chờ. */
public interface PermissionService {
    boolean superAdmin();

    SpaceAccess in(String space);

    Access on(String space, String graph);

    /** Tên những không gian mình có mặt. Quản trị hệ thống thì thấy mọi không gian, không cần hỏi ở đây. */
    Set<String> spaces();

    boolean admin(String space);

    boolean runs(String space, String graph);

    boolean keeps(String space, String graph);
}
