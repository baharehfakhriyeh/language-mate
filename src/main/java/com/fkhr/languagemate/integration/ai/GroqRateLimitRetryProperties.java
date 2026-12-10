package com.fkhr.languagemate.integration.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "languagemate.ai.groq.retry")
public record GroqRateLimitRetryProperties(int maxRetries, Duration maxWait) {
    public GroqRateLimitRetryProperties {
        if (maxRetries < 0) {
            throw new IllegalArgumentException("Groq retry count must not be negative");
        }
        if (maxWait == null || maxWait.isNegative()) {
            throw new IllegalArgumentException("Groq retry wait must not be negative or null");
        }
    }
}
