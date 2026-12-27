package vn.graphplatform.cluster.event;

/**
 * Máy này bắt đầu làm máy chính. Chạy một máy thì sự kiện này tới một lần, ngay khi khởi động xong. Ai có việc phải làm
 * lúc khởi động mà ghi vào bảng SQL hay vào đồ thị thì nghe sự kiện này thay cho {@code ApplicationReadyEvent}, và phải
 * quên những gì đang nhớ trong bộ nhớ, vì máy chính trước đó có thể đã đổi chúng. Việc làm hỏng giữa chừng thì sự kiện
 * được phát lại, nên làm hai lần phải không sao.
 *
 * @param latest đồng hồ của máy chính trước đó đã tới đâu, mili giây; 0 nếu chưa có
 */
public record LeadershipTaken(long latest) {}
