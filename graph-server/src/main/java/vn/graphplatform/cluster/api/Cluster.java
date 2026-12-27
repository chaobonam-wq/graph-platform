package vn.graphplatform.cluster.api;

import java.util.List;
import vn.graphplatform.cluster.model.ClusterMember;

/** Các máy chủ đang cùng giữ dữ liệu, nhìn từ máy chính. */
public interface Cluster {
    /**
     * @param alive máy chính vừa nghe tin máy này trong vài giây gần đây
     * @param behind còn bao nhiêu thay đổi chưa nhận được
     */
    record Server(String id, String httpAddress, String raftAddress, boolean leading, boolean alive, long behind) {}

    /** false là chỉ có một máy, và những việc bên dưới không làm được. */
    boolean enabled();

    /** Máy này đang là máy chính và làm được việc. Chạy một máy thì luôn đúng. */
    boolean leading();

    List<Server> servers();

    /**
     * Nhường vai máy chính cho máy khác. Trả lời rồi mới nhường, vì nhường xong thì máy này không ghi được gì nữa, kể
     * cả nhật ký vận hành.
     */
    void handOver(String id);

    /** Máy mới phải đang chạy sẵn, với cấu hình có kể tên chính nó và các máy ở đây. */
    void add(ClusterMember clusterMember);

    void remove(String id);
}
