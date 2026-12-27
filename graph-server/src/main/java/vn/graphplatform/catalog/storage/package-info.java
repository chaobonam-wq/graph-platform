/**
 * Đường vào kho dữ liệu vật lý. Tách khỏi {@code api} để chỉ miền nào khai báo {@code catalog::storage} mới lấy được
 * kho: {@code graphdata} đọc ghi, {@code operations} sao lưu và khôi phục.
 */
@NamedInterface("storage")
package vn.graphplatform.catalog.storage;

import org.springframework.modulith.NamedInterface;
