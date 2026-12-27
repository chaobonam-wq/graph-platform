/**
 * Hạ tầng HTTP dùng chung: địa chỉ gốc, khuôn câu trả lời, cách báo lỗi, đẩy tin dần về trình duyệt.
 *
 * <ul>
 *   <li>{@code api}: những gì controller của các miền dùng</li>
 *   <li>{@code config}: gắn những cách đó vào Spring MVC</li>
 * </ul>
 */
@ApplicationModule(allowedDependencies = {"shared::paging", "shared::runtime", "shared::error"})
package vn.graphplatform.web;

import org.springframework.modulith.ApplicationModule;
