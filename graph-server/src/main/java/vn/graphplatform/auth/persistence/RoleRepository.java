package vn.graphplatform.auth.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.auth.domain.Role;
import vn.graphplatform.auth.model.Grant;

/** Các vai trò của từng không gian, kèm những quyền mà vai trò đó cho. */
public interface RoleRepository extends ListCrudRepository<Role, Long> {
    List<Role> findBySpaceOrderByName(String space);

    Optional<Role> findByIdAndSpace(long id, String space);

    boolean existsBySpaceAndName(String space, String name);

    @Query("""
            select g.graph, g.can_write, g.can_delete, g.can_execute, g.vertex_labels, g.edge_labels,
              g.hidden_properties
            from role_grant g
            join member_role r on r.role_id = g.role_id
            where r.member_id = :member
            """)
    List<Grant> grantsOf(long member);

    @Modifying
    @Query("delete from role where space = :space")
    void deleteBySpace(String space);

    @Modifying
    @Query("delete from role_grant where graph = :graph and role_id in (select id from role where space = :space)")
    void deleteGrants(String space, String graph);
}
