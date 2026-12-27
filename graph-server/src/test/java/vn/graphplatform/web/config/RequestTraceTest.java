package vn.graphplatform.web.config;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import vn.graphplatform.support.AppTest;

@AppTest
class RequestTraceTest {
    private static final String ADDRESS = "/api/v1.3/auth/status";
    private static final String HEADER = "X-Request-Id";

    @Autowired
    MockMvc web;

    @Test
    @DisplayName("CHU-19: câu trả lời nào cũng có mã, để tìm lại trong nhật ký")
    void everyAnswerHasAnId() throws Exception {
        web.perform(get(ADDRESS)).andExpect(header().string(HEADER, matchesPattern("[0-9a-f]{8}")));
    }

    @Test
    @DisplayName("Bên gọi đặt mã thì dùng mã đó, trừ mã có thể làm rối nhật ký")
    void keepsTheCallersId() throws Exception {
        web.perform(get(ADDRESS).header(HEADER, "cong-thong-tin-42"))
                .andExpect(header().string(HEADER, "cong-thong-tin-42"));
        web.perform(get(ADDRESS).header(HEADER, "x] [dòng giả"))
                .andExpect(header().string(HEADER, matchesPattern("[0-9a-f]{8}")));
    }
}
