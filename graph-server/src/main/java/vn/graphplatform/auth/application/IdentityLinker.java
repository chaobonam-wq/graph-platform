package vn.graphplatform.auth.application;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.graphplatform.auth.domain.Account;
import vn.graphplatform.auth.domain.ExternalUser;
import vn.graphplatform.auth.domain.Identity;
import vn.graphplatform.auth.domain.LoginRefusedException;
import vn.graphplatform.auth.domain.LoginRefusedException.Reason;
import vn.graphplatform.auth.persistence.IdentityRepository;

/** Người bên ngoài ứng với tài khoản nào ở đây. */
@Service
public class IdentityLinker {
    private final IdentityRepository identities;
    private final AccountService accounts;
    private final OidcSettings settings;
    private final TransactionTemplate transaction;

    public IdentityLinker(
            IdentityRepository identities,
            AccountService accounts,
            OidcSettings settings,
            TransactionTemplate transaction) {
        this.identities = identities;
        this.accounts = accounts;
        this.settings = settings;
        this.transaction = transaction;
    }

    /** Tài khoản của người này. Chưa có thì mở mới, nếu cấu hình cho phép. */
    public Account account(ExternalUser who) {
        Account account = known(who).orElseGet(() -> open(who));
        if (account.disabled()) {
            throw new LoginRefusedException(Reason.DISABLED);
        }
        return account;
    }

    private Optional<Account> known(ExternalUser who) {
        return identities
                .findByIssuerAndSubject(who.issuer(), who.subject())
                .flatMap(identity -> accounts.byId(identity.accountId()));
    }

    private Account open(ExternalUser who) {
        boolean ours = settings.emailDomains().isEmpty()
                || settings.emailDomains().stream().anyMatch(who.domain()::equalsIgnoreCase);
        if (!settings.createAccounts() || !ours) {
            throw new LoginRefusedException(Reason.NO_ACCOUNT);
        }
        String name = Stream.of(who.text(settings.usernameClaim()), who.text("email"), who.subject())
                .filter(AccountService::isName)
                .findFirst()
                .orElseThrow(() -> new LoginRefusedException(Reason.BAD_NAME));
        try {
            return transaction.execute(_ -> {
                // Không bao giờ tự nối theo tên: ai đặt được tên 'admin' ở bên kia thì không vì thế mà thành admin ở
                // đây.
                if (accounts.taken(name)) {
                    throw new LoginRefusedException(Reason.NAME_TAKEN);
                }
                Account account = accounts.open(name, who.text("name"));
                identities.save(new Identity(null, account.id(), who.issuer(), who.subject(), LocalDateTime.now()));
                return account;
            });
        } catch (DataIntegrityViolationException e) {
            // Hai yêu cầu đầu tiên của cùng một người đến cùng lúc: yêu cầu kia vừa mở xong.
            return known(who).orElseThrow(() -> new LoginRefusedException(Reason.NAME_TAKEN));
        }
    }

    public Optional<Identity> of(String username) {
        return identities.findByAccountId(accounts.find(username).id());
    }

    @Transactional
    public void link(String username, ExternalUser who) {
        Account account = accounts.find(username);
        Optional<Identity> used = identities.findByIssuerAndSubject(who.issuer(), who.subject());
        if (used.isPresent() && used.get().accountId() == account.id()) {
            return;
        }
        if (used.isPresent()) {
            throw new LoginRefusedException(Reason.USED);
        }
        if (identities.findByAccountId(account.id()).isPresent()) {
            throw new LoginRefusedException(Reason.ALREADY_LINKED);
        }
        identities.save(new Identity(null, account.id(), who.issuer(), who.subject(), LocalDateTime.now()));
    }

    @Transactional
    public void unlink(String username) {
        of(username).ifPresent(identities::delete);
    }
}
