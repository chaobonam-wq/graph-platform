package vn.graphplatform.auth.application;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.auth.api.SpaceRoleService;
import vn.graphplatform.auth.domain.Role;
import vn.graphplatform.auth.model.Grant;
import vn.graphplatform.auth.persistence.MemberRepository;
import vn.graphplatform.auth.persistence.MemberRepository.Seat;
import vn.graphplatform.auth.persistence.RoleRepository;

/** Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa. */
@Service
public class SpaceRoles implements SpaceRoleService {
    private final MemberRepository members;
    private final RoleRepository roles;

    SpaceRoles(MemberRepository members, RoleRepository roles) {
        this.members = members;
        this.roles = roles;
    }

    @Transactional
    @Override
    public void spaceCreated(String space) {
        roles.save(new Role(
                null,
                space,
                "Người xem",
                "Xem dữ liệu, chạy truy vấn và thuật toán",
                Set.of(Grant.of(Grant.EVERY, false, false, true, null, null))));
        roles.save(new Role(
                null,
                space,
                "Người sửa",
                "Như Người xem, thêm quyền ghi và xóa",
                Set.of(Grant.of(Grant.EVERY, true, true, true, null, null))));
    }

    @Transactional
    @Override
    public void spaceDeleted(String space) {
        members.deleteBySpace(space);
        roles.deleteBySpace(space);
    }

    @Transactional
    @Override
    public void graphDeleted(String space, String graph) {
        roles.deleteGrants(space, graph);
    }

    @Override
    public Map<Long, List<Place>> of(Collection<Long> accounts) {
        if (accounts.isEmpty()) {
            return Map.of();
        }
        return members.seats(accounts).stream()
                .collect(Collectors.groupingBy(
                        Seat::accountId,
                        Collectors.mapping(seat -> new Place(seat.space(), seat.admin()), Collectors.toList())));
    }
}
