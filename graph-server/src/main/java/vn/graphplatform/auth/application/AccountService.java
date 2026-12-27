package vn.graphplatform.auth.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.domain.Account;
import vn.graphplatform.auth.event.AccountDeleted;
import vn.graphplatform.auth.persistence.AccountRepository;
import vn.graphplatform.cluster.event.LeadershipTaken;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.text.Names;

/** Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập. */
@Service
public class AccountService implements UserDetailsService {
    private static final Logger LOG = LoggerFactory.getLogger(AccountService.class);
    private static final int MOST_AT_ONCE = 200;
    private static final int SUGGESTIONS = 20;

    /** Đủ để nhận ra một người, không hơn. */
    record Name(String username, String nickname) {}

    /**
     * Những gì quản trị hệ thống nhập cho một tài khoản. Khi sửa, để null là giữ nguyên.
     *
     * @param password khi sửa thì đây là mật khẩu mới do quản trị đặt lại
     */
    public record Form(
            String username,
            String password,
            String nickname,
            String description,
            Boolean superAdmin,
            Boolean disabled) {}

    private final AccountRepository accounts;
    private final PasswordEncoder encoder;
    private final ApplicationEventPublisher events;
    private final String firstPassword;
    private final int shortest;

    AccountService(
            AccountRepository accounts,
            PasswordEncoder encoder,
            ApplicationEventPublisher events,
            @Value("${graph.admin-password}") String firstPassword,
            @Value("${graph.shortest-password}") int shortest) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.events = events;
        this.firstPassword = firstPassword;
        this.shortest = shortest;
    }

    /** Lần chạy đầu chưa có ai thì tạo tài khoản quản trị. */
    @EventListener(LeadershipTaken.class)
    @Transactional
    void onLeadershipTaken() {
        if (accounts.count() == 0) {
            createFirstAdmin();
        }
    }

    private void createFirstAdmin() {
        String password = firstPassword;
        if (password.isBlank()) {
            password = randomPassword();
            LOG.warn("Đã tạo tài khoản admin, mật khẩu: {}  (chỉ hiện một lần, hãy đổi sau khi đăng nhập)", password);
        }
        accounts.save(account(new Form("admin", null, "Quản trị viên", "", true, false), encoder.encode(password)));
    }

    public boolean exists(String username) {
        return accounts.findByUsername(username).isPresent();
    }

    /** Tên này đã có người dùng, không phân biệt chữ hoa chữ thường. */
    public boolean taken(String username) {
        return accounts.taken(username);
    }

    public Optional<Account> byId(long id) {
        return accounts.findById(id);
    }

    public Account find(String username) {
        return accounts.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException(username));
    }

    public List<Account> list(String query) {
        return Names.search(
                accounts.findAllByOrderByUsername(), query, account -> account.username() + " " + account.nickname());
    }

    /** Vài tài khoản có tên khớp, để chọn khi giao quyền. */
    public List<Name> names(String query) {
        return list(query).stream()
                .filter(account -> !account.disabled())
                .limit(SUGGESTIONS)
                .map(account -> new Name(account.username(), account.nickname()))
                .toList();
    }

    /** Phiên đăng nhập từ trước có còn dùng được không: tài khoản chưa bị khóa, bị xóa hay đổi mật khẩu. */
    public boolean stillValid(String username, Object stamp) {
        return accounts.asked(username)
                .filter(account -> !account.disabled() && account.stamp().equals(stamp))
                .isPresent();
    }

    @Transactional
    public List<Account> create(List<Form> forms) {
        check(!forms.isEmpty(), "Danh sách trống");
        check(forms.size() <= MOST_AT_ONCE, "Mỗi lần tạo tối đa %d tài khoản", MOST_AT_ONCE);
        Set<String> names = new HashSet<>();
        for (int i = 0; i < forms.size(); i++) {
            Form form = forms.get(i);
            try {
                checkName(form.username());
                checkPassword(form.username(), form.password());
                if (!names.add(form.username().toLowerCase(Locale.ROOT)) || accounts.taken(form.username())) {
                    throw conflict("Đã có tài khoản '%s'", form.username());
                }
            } catch (DomainException e) {
                throw forms.size() == 1 ? e : e.at("Dòng " + (i + 1));
            }
        }
        // Băm mật khẩu cố ý chậm, nên nhiều tài khoản thì làm cùng lúc trên nhiều nhân.
        List<String> hashes = forms.parallelStream()
                .map(form -> encoder.encode(form.password()))
                .toList();
        return IntStream.range(0, forms.size())
                .mapToObj(i -> accounts.save(account(forms.get(i), hashes.get(i))))
                .toList();
    }

    /**
     * Mở tài khoản cho người đăng nhập bằng cách khác. Mật khẩu là chuỗi ngẫu nhiên không ai biết, quản trị đặt lại
     * được.
     */
    @Transactional
    public Account open(String username, String nickname) {
        return create(List.of(new Form(username, randomPassword(), nickname, "", false, false)))
                .getFirst();
    }

    private static String randomPassword() {
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    private static Account account(Form form, String hash) {
        return new Account(
                null,
                form.username(),
                hash,
                Names.display(form.nickname(), form.username()),
                Names.note(form.description()),
                Boolean.TRUE.equals(form.superAdmin()),
                Boolean.TRUE.equals(form.disabled()),
                UUID.randomUUID().toString(),
                LocalDateTime.now());
    }

    @Transactional
    public Account update(String username, Form form) {
        List<Long> admins = accounts.lockSuperAdmins();
        Account old = hold(username);
        Account changed = old.with(
                form.nickname() == null ? old.nickname() : Names.display(form.nickname(), old.username()),
                form.description() == null ? old.description() : Names.note(form.description()),
                form.superAdmin() == null ? old.superAdmin() : form.superAdmin(),
                form.disabled() == null ? old.disabled() : form.disabled());
        if (!changed.superAdmin() || changed.disabled()) {
            checkOthers(admins, old);
        }
        if (form.password() != null) {
            checkPassword(username, form.password());
            changed = changed.withPassword(encoder.encode(form.password()));
        }
        return accounts.save(changed);
    }

    @Transactional
    public void delete(String username) {
        List<Long> admins = accounts.lockSuperAdmins();
        Account old = hold(username);
        checkOthers(admins, old);
        accounts.delete(old);
        events.publishEvent(new AccountDeleted(username));
    }

    private static void checkOthers(List<Long> admins, Account leaving) {
        check(
                !admins.equals(List.of(leaving.id())),
                "'%s' là quản trị hệ thống cuối cùng, hãy chọn người khác làm quản trị trước",
                leaving.username());
    }

    private Account hold(String username) {
        return accounts.hold(username).orElseThrow(() -> missing("Không có tài khoản '%s'", username));
    }

    /** Người dùng tự đổi tên hiển thị và mô tả của mình. */
    @Transactional
    public Account updateProfile(String username, String nickname, String description) {
        Account old = hold(username);
        return accounts.save(
                old.with(Names.display(nickname, username), Names.note(description), old.superAdmin(), old.disabled()));
    }

    @Transactional
    public Account changePassword(String username, String current, String wanted) {
        Account account = hold(username);
        check(current != null && encoder.matches(current, account.password()), "Mật khẩu hiện tại không đúng");
        checkPassword(username, wanted);
        return accounts.save(account.withPassword(encoder.encode(wanted)));
    }

    /** Chuỗi này dùng làm tên đăng nhập được. */
    public static boolean isName(String username) {
        return username != null
                && username.matches("[A-Za-z0-9][A-Za-z0-9._@-]{1,63}")
                && !username.equalsIgnoreCase(CurrentUser.SYSTEM);
    }

    private static void checkName(String username) {
        check(!CurrentUser.SYSTEM.equalsIgnoreCase(username), "'%s' là tên dành cho máy chủ", username);
        check(
                isName(username),
                "Tên đăng nhập phải từ 2 đến 64 ký tự, chỉ gồm chữ không dấu, số và "
                        + "các dấu . _ @ -, bắt đầu bằng chữ hoặc số");
    }

    private void checkPassword(String username, String password) {
        check(password != null && password.length() >= shortest, "Mật khẩu phải có ít nhất %d ký tự", shortest);
        // Thuật toán bcrypt chỉ dùng 72 byte đầu, dài hơn thì phần sau vô nghĩa.
        check(password.getBytes(StandardCharsets.UTF_8).length <= 72, "Mật khẩu dài quá");
        check(!password.equalsIgnoreCase(username), "Mật khẩu không được trùng với tên đăng nhập");
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        Account account = find(username);
        return User.withUsername(account.username())
                .password(account.password())
                .authorities(List.of())
                .build();
    }
}
