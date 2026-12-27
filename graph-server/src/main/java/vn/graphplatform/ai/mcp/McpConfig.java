package vn.graphplatform.ai.mcp;

import io.modelcontextprotocol.server.McpServer.StatelessSyncSpecification;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.graphplatform.ai.gateway.application.AiOptions;

@Configuration
class McpConfig {
    /**
     * Lời dặn trợ lý nhận được ngay khi nối vào. Để ở tệp riêng vì tệp {@code .properties} không giữ được dấu tiếng
     * Việt.
     */
    @Bean
    McpServerCustomizer<StatelessSyncSpecification> instructions() {
        return server -> server.instructions(AiOptions.text("mcp"));
    }
}
