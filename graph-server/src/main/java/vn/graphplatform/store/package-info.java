/**
 * Mỗi đồ thị có một kho RocksDB. Bắt đầu ở {@link vn.graphplatform.store.engine.GraphStores}.
 *
 * <ul>
 *   <li>{@code config}: đường dẫn và bộ nhớ cấp cho RocksDB.</li>
 *   <li>{@code engine}: tạo, mở, đóng và sao chép kho. GraphStore giữ khóa suốt một lần đọc hoặc ghi.</li>
 *   <li>{@code session}: đọc trên ảnh chụp, duyệt khoảng khóa và chốt giao dịch.</li>
 *   <li>{@code model}: Table liệt kê các bảng đã lưu trong kho.</li>
 *   <li>{@code bytes}: xếp giá trị vào dãy byte và đọc lại.</li>
 *   <li>{@code log}: thay đổi được gửi qua nhật ký chung của cụm.</li>
 *   <li>{@code error}: lỗi của kho và xung đột giao dịch.</li>
 * </ul>
 *
 * <p>Đọc một đỉnh theo thứ tự GraphStores.open → GraphStore.read → StoreSessions.read → SnapshotReader.get.
 * Khi ghi, GraphStore.write giao cho StoreSessions.write tạo giao dịch và thử lại nếu xung đột.
 * Bài thử tương ứng ở {@code store/engine/GraphStoreTest} và {@code store/session/TogetherTest}.
 */
@ApplicationModule(allowedDependencies = "shared::error")
package vn.graphplatform.store;

import org.springframework.modulith.ApplicationModule;
