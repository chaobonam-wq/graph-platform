package vn.graphplatform.cluster.event;

/** Máy này thôi làm máy chính. Việc đang chạy nền phải dừng; máy chính mới sẽ làm tiếp. */
public record LeadershipLost() {}
