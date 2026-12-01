package kz.narxoz.saq;

import kz.narxoz.saq.config.AppProperties;
import kz.narxoz.saq.config.FraudProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({FraudProperties.class, AppProperties.class})
public class SaqApplication {

    public static void main(String[] args) {
        SpringApplication.run(SaqApplication.class, args);
    }
}
