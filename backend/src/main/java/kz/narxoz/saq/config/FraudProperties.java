package kz.narxoz.saq.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fraud")
public record FraudProperties(String hashSalt, int fraudThreshold, UrlFetch urlFetch) {

    public record UrlFetch(int timeoutMs, String userAgent, boolean marketplacesOnly) {
    }
}
