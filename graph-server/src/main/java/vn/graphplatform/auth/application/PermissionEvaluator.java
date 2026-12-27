package vn.graphplatform.auth.application;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.domain.Account;
import vn.graphplatform.auth.domain.Member;
import vn.graphplatform.auth.model.Access;
import vn.graphplatform.auth.model.SpaceAccess;
import vn.graphplatform.auth.persistence.AccountRepository;
import vn.graphplatform.auth.persistence.MemberRepository;
import vn.graphplatform.auth.persistence.RoleRepository;
import vn.graphplatform.web.api.RequestCache;

/**
 * Người hiện tại được làm gì. Đọc từ SQL ở mỗi yêu cầu, nên đổi quyền là có tác dụng ngay, kể cả với phiên đang mở và
 * tác vụ đang chờ. Trong cùng một yêu cầu thì chỉ đọc một lần, xem {@link RequestCache}.
 */
@Service("permissions")
public class PermissionEvaluator implements PermissionService {
    private final AccountRepository accounts;
    private final MemberRepository members;
    private final RoleRepository roles;

    PermissionEvaluator(AccountRepository accounts, MemberRepository members, RoleRepository roles) {
        this.accounts = accounts;
        this.members = members;
        this.roles = roles;
    }

    @Override
    public boolean superAdmin() {
        return CurrentUser.isSystem() || me().filter(Account::superAdmin).isPresent();
    }

    @Override
    public SpaceAccess in(String space) {
        if (CurrentUser.isSystem()) {
            return SpaceAccess.ADMIN;
        }
        Account me = me().orElse(null);
        if (me == null) {
            return SpaceAccess.NONE;
        }
        if (me.superAdmin()) {
            return SpaceAccess.ADMIN;
        }
        return RequestCache.get("access " + me.id() + " " + space, () -> {
            Member member = members(me).stream()
                    .filter(one -> one.space().equals(space))
                    .findFirst()
                    .orElse(null);
            if (member == null) {
                return SpaceAccess.NONE;
            }
            return member.admin() ? SpaceAccess.ADMIN : SpaceAccess.of(roles.grantsOf(member.id()));
        });
    }

    @Override
    public Access on(String space, String graph) {
        return in(space).on(graph);
    }

    @Override
    public Set<String> spaces() {
        return me().stream()
                .flatMap(me -> members(me).stream())
                .map(Member::space)
                .collect(Collectors.toSet());
    }

    /** Tên những không gian mình quản trị. */
    public Set<String> adminSpaces() {
        return me().stream()
                .flatMap(me -> members(me).stream())
                .filter(Member::admin)
                .map(Member::space)
                .collect(Collectors.toSet());
    }

    /** Tên những không gian mình được ghi vào ít nhất một đồ thị. */
    public Set<String> writableSpaces() {
        return spaces().stream().filter(this::writesIn).collect(Collectors.toSet());
    }

    // Những hàm dưới đây dành cho các nhãn trong Allow.

    public boolean signedIn() {
        return CurrentUser.signedIn() && me().isPresent();
    }

    @Override
    public boolean admin(String space) {
        return in(space).admin();
    }

    public boolean member(String space) {
        return in(space).member();
    }

    public boolean writesIn(String space) {
        return in(space).writes();
    }

    public boolean writes(String space, String graph) {
        return on(space, graph).some(Access.Action.WRITE);
    }

    public boolean reads(String space, String graph) {
        return on(space, graph).any();
    }

    @Override
    public boolean runs(String space, String graph) {
        return on(space, graph).execute();
    }

    @Override
    public boolean keeps(String space, String graph) {
        return on(space, graph).keeps();
    }

    private Optional<Account> me() {
        return accounts.asked(CurrentUser.name()).filter(account -> !account.disabled());
    }

    private List<Member> members(Account account) {
        return RequestCache.get("members " + account.id(), () -> members.findByAccountId(account.id()));
    }
}
