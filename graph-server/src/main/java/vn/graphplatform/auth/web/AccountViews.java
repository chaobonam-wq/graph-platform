package vn.graphplatform.auth.web;

import java.util.LinkedHashMap;
import java.util.Map;
import vn.graphplatform.auth.domain.Account;

/** Một tài khoản dưới dạng trả về cho giao diện. Không bao giờ kèm mật khẩu, kể cả bản đã băm. */
final class AccountViews {
    private AccountViews() {}

    /** Cho quản trị viên xem. */
    public static Map<String, Object> managed(Account account, Object spaces) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("username", account.username());
        view.put("nickname", account.nickname());
        view.put("description", account.description());
        view.put("super_admin", account.superAdmin());
        view.put("disabled", account.disabled());
        view.put("created_at", account.createdAt());
        view.put("spaces", spaces);
        return view;
    }

    /** Cho chính người đó xem. Tên trường theo giao diện Hubble. */
    public static Map<String, Object> own(Account account) {
        return Map.of(
                "id",
                account.username(),
                "user_name",
                account.username(),
                "user_nickname",
                account.nickname(),
                "user_description",
                account.description(),
                "user_create",
                account.createdAt(),
                "is_superadmin",
                account.superAdmin());
    }
}
