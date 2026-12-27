package vn.graphplatform.auth.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Ai gọi được một địa chỉ API. Mỗi hàm trong controller mang đúng một nhãn ở đây, có kiểm thử canh việc này.
 * Các nhãn có {@code Space} và {@code Graph} cần tham số tên là {@code space} và {@code graph}.
 */
public final class Allow {
    private Allow() {}

    /** Cả người chưa đăng nhập. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("permitAll()")
    public @interface Anyone {}

    /** Mọi người có tài khoản, kể cả khi gọi bằng API token. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("isAuthenticated()")
    public @interface User {}

    /** Phải đăng nhập bằng mật khẩu, API token không dùng được: đổi mật khẩu, tạo token. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("@permissions.signedIn()")
    public @interface SignedIn {}

    /** Chỉ quản trị hệ thống. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("@permissions.superAdmin()")
    public @interface SuperAdmin {}

    /** Quản trị của không gian đồ thị này, hoặc quản trị hệ thống. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("@permissions.admin(#space)")
    public @interface SpaceAdmin {}

    /** Mọi thành viên của không gian đồ thị này, kể cả người chưa có vai trò nào. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("@permissions.member(#space)")
    public @interface SpaceMember {}

    /**
     * Được xem ít nhất một phần đồ thị. Ghi và xóa đỉnh, cạnh cũng dùng nhãn này, vì quyền ghi và xóa còn tùy từng loại
     * nên được kiểm lúc ghi.
     */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("@permissions.reads(#space, #graph)")
    public @interface GraphReader {}

    /** Ghi được vào ít nhất một đồ thị của không gian, nên dùng được các nguồn dữ liệu. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("@permissions.writesIn(#space)")
    public @interface SpaceWriter {}

    /** Ghi được ít nhất một loại đỉnh hoặc cạnh. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("@permissions.writes(#space, #graph)")
    public @interface GraphWriter {}

    /** Được chạy câu truy vấn và thuật toán. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("@permissions.runs(#space, #graph)")
    public @interface GraphRunner {}

    /** Ghi và xóa được mọi loại, nên đổi được cả schema. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("@permissions.keeps(#space, #graph)")
    public @interface GraphKeeper {}
}
