package vn.graphplatform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Điểm bắt đầu của cả máy chủ. Spring quét các gói nằm dưới gói này để tìm bean. */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class GraphPlatformApplication {
    public static void main(String[] args) {
        SpringApplication.run(GraphPlatformApplication.class, args);
    }
}
