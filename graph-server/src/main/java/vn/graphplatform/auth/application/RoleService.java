package vn.graphplatform.auth.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.auth.domain.Role;
import vn.graphplatform.auth.model.Grant;
import vn.graphplatform.auth.persistence.RoleRepository;
import vn.graphplatform.shared.text.Names;

/** Các vai trò mà quản trị không gian tự đặt ra. */
@Service
public class RoleService {
    private static final int MOST_GRANTS = 200;

    private final RoleRepository roles;

    public RoleService(RoleRepository roles) {
        this.roles = roles;
    }

    public List<Role> list(String space) {
        return roles.findBySpaceOrderByName(space);
    }

    @Transactional
    public Role save(String space, Long id, String rawName, String description, List<Grant.Form> forms) {
        Role old = id == null ? null : find(space, id);
        String name = Names.display(rawName, "");
        check(!name.isEmpty(), "Chưa đặt tên cho vai trò");
        if ((old == null || !old.name().equals(name)) && roles.existsBySpaceAndName(space, name)) {
            throw conflict("Đã có vai trò '%s'", name);
        }
        List<Grant.Form> wanted = Objects.requireNonNullElse(forms, List.of());
        check(!wanted.isEmpty(), "Vai trò cần ít nhất một dòng quyền");
        check(wanted.size() <= MOST_GRANTS, "Vai trò có tối đa %d dòng quyền", MOST_GRANTS);
        // Một đồ thị có thể có nhiều dòng, ví dụ xem mọi loại nhưng chỉ ghi loại Person. Dòng giống hệt nhau thì chỉ
        // giữ một.
        // Không được gộp các dòng khác nhau, vì gộp lại thì thành ghi được mọi loại.
        Set<Grant> grants = wanted.stream().map(Grant.Form::grant).collect(Collectors.toSet());
        return roles.save(new Role(id, space, name, Names.note(description), grants));
    }

    @Transactional
    public void remove(String space, long id) {
        roles.delete(find(space, id));
    }

    public Role find(String space, long id) {
        return roles.findByIdAndSpace(id, space).orElseThrow(() -> missing("Vai trò này không còn"));
    }
}
