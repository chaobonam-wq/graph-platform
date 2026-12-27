package vn.graphplatform.auth.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa. */
public interface SpaceRoleService {
    /** Một không gian mà một người có mặt. */
    record Place(String space, boolean admin) {}

    /** Không gian mới có sẵn hai vai trò hay dùng, sửa hay xóa tùy ý. */
    void spaceCreated(String space);

    void spaceDeleted(String space);

    /** Thu hồi mọi quyền cấp riêng cho đồ thị này. Sau này có đồ thị trùng tên thì không ai được thừa hưởng. */
    void graphDeleted(String space, String graph);

    /** Những không gian mà từng người có mặt. Ai không ở đâu cả thì không có trong kết quả. */
    Map<Long, List<Place>> of(Collection<Long> accounts);
}
