package vn.graphplatform.ingest.publish.integration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.support.ProducerListener;

@Configuration(proxyBeanMethods = false)
class PublishConfig {
    /**
     * Bộ nghe có sẵn của Spring ghi khóa của tin gửi hỏng vào log, mà khóa là ID của đỉnh, tức là dữ liệu của người
     * dùng.
     */
    @Bean
    ProducerListener<Object, Object> quietListener() {
        return new ProducerListener<>() {};
    }
}
