package vn.graphplatform.auth.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.auth.domain.Account;
import vn.graphplatform.auth.domain.ApiToken;
import vn.graphplatform.auth.persistence.AccountRepository;
import vn.graphplatform.auth.persistence.TokenRepository;
import vn.graphplatform.cluster.api.Cluster;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.RequestCache;

/** API token của từng người. */
@Service
public class TokenService {
    private static final String PREFIX = "gp_";
    private static final int MOST = 20;
    private static final int LONGEST_DAYS = 3650;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** @param secret chuỗi để dán vào chương trình, sau này không xem lại được */
    public record Created(ApiToken token, String secret) {}

    private final TokenRepository tokens;
    private final AccountRepository accounts;
    private final Cluster cluster;

    TokenService(TokenRepository tokens, AccountRepository accounts, Cluster cluster) {
        this.tokens = tokens;
        this.accounts = accounts;
        this.cluster = cluster;
    }

    public List<ApiToken> list(Account owner) {
        return tokens.findByAccountIdOrderByIdDesc(owner.id());
    }

    /** @param days dùng được bao nhiêu ngày, null là không hết hạn */
    @Transactional
    public Created create(Account owner, String rawName, Integer days) {
        String name = Names.display(rawName, "");
        check(!name.isEmpty(), "Hãy đặt tên để sau này nhớ token này dùng ở đâu");
        check(days == null || days >= 1 && days <= LONGEST_DAYS, "Thời hạn phải từ 1 đến %d ngày", LONGEST_DAYS);
        check(list(owner).size() < MOST, "Mỗi người có tối đa %d token, hãy xóa bớt token cũ", MOST);
        String secret = secret();
        LocalDateTime now = LocalDateTime.now();
        return new Created(
                tokens.save(new ApiToken(
                        null, owner.id(), name, hash(secret), now, days == null ? null : now.plusDays(days), null)),
                secret);
    }

    private static String secret() {
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    @Transactional
    public void delete(Account owner, long id) {
        tokens.delete(find(owner, id));
    }

    public ApiToken find(Account owner, long id) {
        return tokens.findById(id)
                .filter(token -> token.accountId() == owner.id())
                .orElseThrow(() -> missing("Token này không còn"));
    }

    /** Chuỗi này do máy chủ này sinh ra, không phải JWT của nơi khác. */
    public static boolean isOurs(String secret) {
        return secret.startsWith(PREFIX);
    }

    /** Chủ của token, rỗng nếu token sai, hết hạn hoặc chủ đang bị khóa. */
    public Optional<String> owner(String secret) {
        LocalDateTime now = LocalDateTime.now();
        ApiToken token = tokens.findByHash(hash(secret))
                .filter(found -> found.expiresAt() == null || found.expiresAt().isAfter(now))
                .orElse(null);
        if (token == null) {
            return Optional.empty();
        }
        // Ghi lại lúc dùng, nhưng chương trình gọi liên tục thì mỗi phút ghi một lần là đủ. Máy phụ chỉ trả lời
        // /actuator và không ghi được gì.
        boolean recorded = token.lastUsed() != null && !token.lastUsed().isBefore(now.minusMinutes(1));
        if (!recorded && cluster.leading()) {
            tokens.used(token.id(), now);
        }
        Optional<Account> owner = accounts.findById(token.accountId()).filter(account -> !account.disabled());
        owner.ifPresent(account -> RequestCache.put("account " + account.username(), owner));
        return owner.map(Account::username);
    }

    /** Token là chuỗi ngẫu nhiên dài nên băm nhanh là đủ, không cần cố ý làm chậm như mật khẩu. */
    private static String hash(String secret) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
