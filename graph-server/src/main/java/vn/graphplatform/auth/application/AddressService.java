package vn.graphplatform.auth.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;

import java.net.InetAddress;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import vn.graphplatform.auth.domain.AllowedAddress;
import vn.graphplatform.auth.persistence.AllowedAddressRepository;

/**
 * Những địa chỉ mạng được phép gọi máy chủ. Danh sách trống thì ai cũng gọi được. Từ chính máy chủ thì luôn gọi được.
 */
@Service
public class AddressService {
    private final AllowedAddressRepository addresses;

    AddressService(AllowedAddressRepository addresses) {
        this.addresses = addresses;
    }

    public List<AllowedAddress> list() {
        return addresses.findAllByOrderById();
    }

    public boolean allows(String remote) {
        return allows(list(), remote);
    }

    private static boolean allows(List<AllowedAddress> list, String remote) {
        return list.isEmpty()
                || InetAddress.ofLiteral(remote).isLoopbackAddress()
                || list.stream().anyMatch(item -> new IpAddressMatcher(item.address()).matches(remote));
    }

    public boolean valid(String address) {
        try {
            new IpAddressMatcher(address);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Địa chỉ của người đang gọi. */
    public static String current() {
        return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes())
                .getRequest()
                .getRemoteAddr();
    }

    @Transactional
    public AllowedAddress add(String raw, String note) {
        String address = raw == null ? "" : raw.strip();
        check(valid(address), "'%s' không phải địa chỉ mạng, hãy viết như 10.1.2.3 hoặc 10.1.0.0/16", address);
        if (addresses.existsByAddress(address)) {
            throw conflict("Đã có địa chỉ '%s'", address);
        }
        String text = note == null ? "" : note.strip();
        check(text.length() <= 200, "Ghi chú dài tối đa 200 ký tự");
        AllowedAddress added = new AllowedAddress(null, address, text, LocalDateTime.now());
        List<AllowedAddress> after = new ArrayList<>(list());
        after.add(added);
        checkSelf(after);
        return addresses.save(added);
    }

    @Transactional
    public void remove(long id) {
        checkSelf(list().stream().filter(item -> item.id() != id).toList());
        addresses.deleteById(id);
    }

    private static void checkSelf(List<AllowedAddress> after) {
        check(
                allows(after, current()),
                "Đổi như vậy thì chính bạn, đang ở địa chỉ %s, sẽ không vào được nữa",
                current());
    }
}
