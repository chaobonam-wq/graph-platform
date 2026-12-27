package vn.graphplatform.auth.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.auth.domain.Account;
import vn.graphplatform.auth.domain.Member;
import vn.graphplatform.auth.domain.Role;
import vn.graphplatform.auth.persistence.AccountRepository;
import vn.graphplatform.auth.persistence.MemberRepository;
import vn.graphplatform.auth.persistence.RoleRepository;

/** Thành viên và vai trò của từng không gian. */
@Service
public class MemberService {
    /** @param roles số hiệu các vai trò */
    record MemberView(String username, String nickname, boolean admin, List<Long> roles) {}

    private final MemberRepository members;
    private final RoleRepository roles;
    private final AccountRepository accounts;

    MemberService(MemberRepository members, RoleRepository roles, AccountRepository accounts) {
        this.members = members;
        this.roles = roles;
        this.accounts = accounts;
    }

    public List<MemberView> members(String space) {
        Map<Long, Account> names =
                accounts.findAll().stream().collect(Collectors.toMap(Account::id, Function.identity()));
        return members.findBySpace(space).stream()
                .map(member -> view(member, names.get(member.accountId())))
                .sorted(Comparator.comparing(MemberView::username))
                .toList();
    }

    private static MemberView view(Member member, Account account) {
        return new MemberView(
                account.username(),
                account.nickname(),
                member.admin(),
                member.roles().stream().map(Member.MemberRole::roleId).sorted().toList());
    }

    /** Thêm người vào không gian, hoặc thay toàn bộ vai trò của họ trong đó. */
    @Transactional
    public MemberView save(String space, String username, boolean admin, List<Long> wanted) {
        Account account = account(username);
        Set<Long> known =
                roles.findBySpaceOrderByName(space).stream().map(Role::id).collect(Collectors.toSet());
        Set<Long> chosen = wanted == null ? Set.of() : new HashSet<>(wanted);
        check(known.containsAll(chosen), "Có vai trò không còn, hãy tải lại trang");
        Optional<Member> old = members.findBySpaceAndAccountId(space, account.id());
        check(admin || !chosen.isEmpty(), "Hãy chọn ít nhất một vai trò, hoặc cho làm quản trị không gian");
        return view(
                members.save(new Member(
                        old.map(Member::id).orElse(null),
                        space,
                        account.id(),
                        admin,
                        chosen.stream().map(Member.MemberRole::new).collect(Collectors.toSet()))),
                account);
    }

    @Transactional
    public void remove(String space, String username) {
        members.delete(members.findBySpaceAndAccountId(space, account(username).id())
                .orElseThrow(() -> missing("'%s' không có trong không gian này", username)));
    }

    private Account account(String username) {
        return accounts.findByUsername(username).orElseThrow(() -> missing("Không có tài khoản '%s'", username));
    }
}
