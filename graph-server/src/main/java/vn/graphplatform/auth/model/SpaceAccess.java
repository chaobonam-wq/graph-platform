package vn.graphplatform.auth.model;

import java.util.List;

/** Một người được làm gì trong một không gian. Lấy một lần rồi hỏi cho nhiều đồ thị. */
public final class SpaceAccess {
    public static final SpaceAccess ADMIN = new SpaceAccess(true, true, List.of());
    public static final SpaceAccess NONE = new SpaceAccess(false, false, List.of());

    private final boolean admin;
    private final boolean member;
    private final List<Grant> grants;

    private SpaceAccess(boolean admin, boolean member, List<Grant> grants) {
        this.admin = admin;
        this.member = member;
        this.grants = grants;
    }

    public static SpaceAccess of(List<Grant> grants) {
        return new SpaceAccess(false, true, grants);
    }

    /** Quản trị không gian này, hoặc quản trị hệ thống. */
    public boolean admin() {
        return admin;
    }

    public boolean member() {
        return member;
    }

    /** Có được ghi vào ít nhất một đồ thị của không gian không. */
    public boolean writes() {
        return admin || grants.stream().anyMatch(Grant::canWrite);
    }

    public Access on(String graph) {
        if (admin) {
            return Access.ALL;
        }
        List<Grant> mine = grants.stream().filter(grant -> grant.covers(graph)).toList();
        return new Access(mine.stream().map(Grant::part).toList(), mine.stream().anyMatch(Grant::canExecute));
    }
}
