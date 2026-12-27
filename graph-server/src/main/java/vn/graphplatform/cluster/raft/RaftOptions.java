package vn.graphplatform.cluster.raft;

import java.util.List;
import java.util.concurrent.TimeUnit;
import org.apache.ratis.conf.RaftProperties;
import org.apache.ratis.grpc.GrpcConfigKeys;
import org.apache.ratis.server.RaftServerConfigKeys;
import org.apache.ratis.server.RaftServerConfigKeys.Log;
import org.apache.ratis.server.RaftServerConfigKeys.Read;
import org.apache.ratis.server.RaftServerConfigKeys.Rpc;
import org.apache.ratis.server.RaftServerConfigKeys.Snapshot;
import org.apache.ratis.util.SizeInBytes;
import org.apache.ratis.util.TimeDuration;
import vn.graphplatform.cluster.config.ClusterSettings;

/** Cấu hình của Ratis. Các con số chọn theo lần đo ghi ở THIET-KE.md. */
final class RaftOptions {
    /** Phần bọc quanh một thay đổi khi nằm trong nhật ký và khi đi trên mạng. */
    private static final long WRAPPING = 1 << 20;

    private static final long SEGMENT = 32 << 20;

    private RaftOptions() {}

    static RaftProperties of(ClusterSettings settings) {
        RaftProperties to = new RaftProperties();
        RaftServerConfigKeys.setStorageDir(
                to, List.of(settings.directory().resolve("log").toFile()));
        GrpcConfigKeys.Server.setPort(to, settings.self().raftPort());
        elections(to, settings.electionTimeout().toMillis());
        sizes(to, settings.largestWrite().toBytes() + WRAPPING);

        // Máy vừa thêm vào có thể đang ở nhịp chờ nối lại của lần thêm hụt trước.
        RaftServerConfigKeys.setStagingTimeout(to, TimeDuration.valueOf(30, TimeUnit.SECONDS));

        // Trả lời đọc được ngay khi đa số máy vừa xác nhận máy chính, không phải hỏi lại từng lần.
        Read.setOption(to, Read.Option.LINEARIZABLE);
        Read.setLeaderLeaseEnabled(to, true);

        // Ổ đĩa là chỗ chậm nhất. Hai dòng này gom nhiều thay đổi vào một lần chờ ổ đĩa, nhanh gấp gần năm lần khi có
        // nhiều người cùng ghi.
        Log.setLogMetadataEnabled(to, false);
        GrpcConfigKeys.Server.setLeaderOutstandingAppendsMax(to, 1);

        // Chép trọn bộ kho thì tự làm qua HTTP; Ratis chỉ báo là cần. Lúc nào đẩy xuống ổ đĩa cũng tự quyết.
        Log.Appender.setInstallSnapshotEnabled(to, false);
        Snapshot.setAutoTriggerEnabled(to, false);
        // Nếu không thì Ratis lặng lẽ bỏ qua khi mới có chưa tới 1024 thay đổi, dù chúng rất lớn.
        Snapshot.setCreationGap(to, 1);
        Snapshot.setTriggerWhenStopEnabled(to, false);
        Snapshot.setTriggerWhenRemoveEnabled(to, false);
        Log.setPurgeUptoSnapshotIndex(to, true);
        Log.setPurgeGap(to, 1);
        return to;
    }

    private static void elections(RaftProperties to, long timeout) {
        Rpc.setTimeoutMin(to, ms(timeout));
        Rpc.setTimeoutMax(to, ms(timeout * 2));
        Rpc.setFirstElectionTimeoutMin(to, ms(timeout / 2));
        Rpc.setFirstElectionTimeoutMax(to, ms(timeout));
    }

    /** Thay đổi lớn nhất phải lọt qua mọi vùng đệm trên đường đi của nó. */
    private static void sizes(RaftProperties to, long largest) {
        Log.setSegmentSizeMax(to, SizeInBytes.valueOf(SEGMENT));
        Log.setPreallocatedSize(to, SizeInBytes.valueOf(1 << 20));
        Log.setSegmentCacheSizeMax(to, SizeInBytes.valueOf(2 * largest));
        Log.Appender.setBufferByteLimit(to, SizeInBytes.valueOf(largest));
        Log.setWriteBufferSize(to, SizeInBytes.valueOf(largest + WRAPPING));
        Log.setQueueByteLimit(to, SizeInBytes.valueOf(3 * largest));
        RaftServerConfigKeys.Write.setByteLimit(to, SizeInBytes.valueOf(3 * largest));
        GrpcConfigKeys.setMessageSizeMax(to, SizeInBytes.valueOf(largest + 2 * WRAPPING));
        GrpcConfigKeys.setFlowControlWindow(to, SizeInBytes.valueOf(4 << 20));
    }

    private static TimeDuration ms(long value) {
        return TimeDuration.valueOf(value, TimeUnit.MILLISECONDS);
    }
}
