package vn.graphplatform.cluster.raft;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.apache.ratis.proto.RaftProtos.ServerRpcProto;
import org.apache.ratis.protocol.RaftPeer;
import org.apache.ratis.protocol.RaftPeerId;
import org.apache.ratis.protocol.SetConfigurationRequest;
import org.apache.ratis.protocol.TransferLeadershipRequest;
import org.apache.ratis.server.RaftServer.Division;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;
import vn.graphplatform.cluster.api.Cluster;
import vn.graphplatform.cluster.model.ClusterMember;

/**
 * Xem và đổi thành phần của cụm. Chỉ máy chính làm được, mà yêu cầu nào cũng được chuyển tới máy chính nên không phải
 * lo.
 */
@Component
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class RaftCluster implements Cluster {
    private static final Logger LOG = LoggerFactory.getLogger(RaftCluster.class);
    private static final long HAND_OVER_MS = 5_000;
    private static final long ANSWER_FIRST_MS = 300;
    private static final int REACH_MS = 3_000;
    /** Máy nào im lâu hơn thế này thì coi là không liên lạc được. */
    private static final long SILENT_MS = 5_000;

    private final RaftNode node;

    RaftCluster(RaftNode node) {
        this.node = node;
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public boolean leading() {
        return node.leading();
    }

    @Override
    public List<Server> servers() {
        Division division = node.division();
        long last = division.getRaftLog().getLastEntryTermIndex() == null
                ? 0
                : division.getRaftLog().getLastEntryTermIndex().getIndex();
        List<ServerRpcProto> followers =
                division.getInfo().getRoleInfoProto().getLeaderInfo().getFollowerInfoList();
        long[] received = division.getInfo().getFollowerMatchIndices();
        RaftPeerId leader = division.getInfo().getLeaderId();
        List<Server> servers = new ArrayList<>();
        for (RaftPeer peer : peers()) {
            boolean isLeader = peer.getId().equals(leader);
            boolean alive = isLeader;
            long behind = 0;
            for (int i = 0; i < followers.size() && !isLeader; i++) {
                if (!RaftPeerId.valueOf(followers.get(i).getId().getId()).equals(peer.getId())) {
                    continue;
                }
                alive = followers.get(i).getLastRpcElapsedTimeMs() < SILENT_MS;
                behind = received != null && i < received.length ? Math.max(0, last - received[i]) : 0;
            }
            servers.add(new Server(
                    peer.getId().toString(), peer.getAdminAddress(), peer.getAddress(), isLeader, alive, behind));
        }
        servers.sort(Comparator.comparing(Server::id));
        return servers;
    }

    private Collection<RaftPeer> peers() {
        return node.division().getRaftConf().getCurrentPeers();
    }

    @Override
    public void handOver(String id) {
        Server next = servers().stream()
                .filter(server -> server.id().equals(id))
                .findFirst()
                .orElseThrow(() -> bad("Cụm không có máy '%s'", id));
        check(!next.leading(), "Máy '%s' đang là máy chính rồi", id);
        check(next.alive(), "Không liên lạc được với máy '%s' nên chưa nhường được", id);
        CompletableFuture.delayedExecutor(
                        ANSWER_FIRST_MS,
                        TimeUnit.MILLISECONDS,
                        work -> Thread.ofVirtual().start(work))
                .execute(() -> {
                    try {
                        handOverNow(id);
                    } catch (RuntimeException e) {
                        LOG.warn("Máy này vẫn là máy chính", e);
                    }
                });
    }

    void handOverNow(String id) {
        node.finishRequests();
        try {
            node.change(
                    "Chưa nhường được cho máy '" + id + "'",
                    (server, client, group, call) -> server.transferLeadership(new TransferLeadershipRequest(
                            client, node.self(), group, call, RaftPeerId.valueOf(id), HAND_OVER_MS)));
        } finally {
            node.acceptRequests();
        }
    }

    /** Thôi làm máy chính, máy nào thay cũng được. */
    void giveUp() {
        servers().stream()
                .filter(other -> !other.leading() && other.alive())
                .min(Comparator.comparing(Server::behind))
                .ifPresent(next -> handOverNow(next.id()));
    }

    @Override
    public void add(ClusterMember clusterMember) {
        List<RaftPeer> after = new ArrayList<>(peers());
        check(
                after.stream().noneMatch(peer -> peer.getId().toString().equals(clusterMember.id())),
                "Cụm đã có máy '%s'",
                clusterMember.id());
        reach(clusterMember, clusterMember.httpPort());
        reach(clusterMember, clusterMember.raftPort());
        after.add(RaftNode.peer(clusterMember));
        reconfigure("Chưa thêm được máy '" + clusterMember.id() + "'", after);
    }

    /** Hỏi trước cho nhanh. Để Ratis tự phát hiện thì mất nửa phút. */
    private static void reach(ClusterMember clusterMember, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(clusterMember.host(), port), REACH_MS);
        } catch (IOException e) {
            throw bad(
                    "Không nối được tới %s:%d, hãy xem máy '%s' đã chạy chưa",
                    clusterMember.host(), port, clusterMember.id());
        }
    }

    @Override
    public void remove(String id) {
        List<Server> others =
                servers().stream().filter(server -> !server.id().equals(id)).toList();
        List<RaftPeer> after = new ArrayList<>(peers());
        check(after.removeIf(peer -> peer.getId().toString().equals(id)), "Cụm không có máy '%s'", id);
        check(!after.isEmpty(), "Không bỏ được máy cuối cùng");
        check(
                !RaftPeerId.valueOf(id).equals(node.self()),
                "Máy này đang là máy chính, hãy nhường vai đó cho máy khác trước");
        check(
                others.stream().filter(Server::alive).count() * 2 > others.size(),
                "Bỏ máy '%s' thì không còn quá nửa số máy đang chạy, hệ thống sẽ dừng",
                id);
        reconfigure("Chưa bỏ được máy '" + id + "'", after);
    }

    private void reconfigure(String failure, List<RaftPeer> after) {
        node.change(
                failure,
                (server, client, group, call) -> server.setConfiguration(new SetConfigurationRequest(
                        client,
                        node.self(),
                        group,
                        call,
                        SetConfigurationRequest.Arguments.newBuilder()
                                .setServersInNewConf(after)
                                .build())));
    }
}
