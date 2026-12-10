package com.fkhr.languagemate.integration.ai;

import com.openai.errors.RateLimitException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Retries only synchronous Groq model calls rejected by a temporary rate limit. */
final class GroqRateLimitRetryChatModel implements ChatModel {

    private static final Logger LOGGER = LoggerFactory.getLogger(GroqRateLimitRetryChatModel.class);
    private static final Duration FALLBACK_DELAY = Duration.ofSeconds(1);
    private static final Pattern MESSAGE_RETRY_DELAY = Pattern.compile(
            "(?i)try again in\\s+(\\d+(?:\\.\\d+)?)\\s*(ms|milliseconds?|s|seconds?)");

    private final ChatModel delegate;
    private final GroqRateLimitRetryProperties properties;

    GroqRateLimitRetryChatModel(ChatModel delegate, GroqRateLimitRetryProperties properties) {
        this.delegate = Objects.requireNonNull(delegate);
        this.properties = Objects.requireNonNull(properties);
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        int retries = 0;
        Duration totalWait = Duration.ZERO;
        while (true) {
            try {
                return delegate.call(prompt);
            } catch (RuntimeException failure) {
                RateLimitException rateLimit = findRateLimit(failure);
                if (rateLimit == null || retries >= properties.maxRetries()) {
                    throw failure;
                }

                Duration delay = retryDelay(rateLimit, retries);
                if (delay.isNegative() || totalWait.plus(delay).compareTo(properties.maxWait()) > 0) {
                    throw failure;
                }

                LOGGER.debug("Groq rate limit reached; retry {}/{} after {} ms",
                        retries + 1, properties.maxRetries(), delay.toMillis());
                try {
                    if (!delay.isZero()) {
                        Thread.sleep(delay.toMillis());
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw failure;
                }
                totalWait = totalWait.plus(delay);
                retries++;
            }
        }
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return delegate.stream(prompt);
    }

    @Override
    public ChatOptions getOptions() {
        return delegate.getOptions();
    }

    private static RateLimitException findRateLimit(Throwable failure) {
        Throwable current = failure;
        while (current != null && current.getCause() != current) {
            if (current instanceof RateLimitException rateLimit) {
                return rateLimit;
            }
            current = current.getCause();
        }
        return current instanceof RateLimitException rateLimit ? rateLimit : null;
    }

    private static Duration retryDelay(RateLimitException failure, int retries) {
        Optional<Duration> providerDelay = headerDelay(failure, "retry-after-ms", true)
                .or(() -> headerDelay(failure, "retry-after", false))
                .or(() -> messageDelay(failure));
        return providerDelay.orElse(FALLBACK_DELAY.multipliedBy(1L << Math.min(retries, 4)));
    }

    private static Optional<Duration> messageDelay(RateLimitException failure) {
        String message = failure.getMessage();
        if (message == null) {
            return Optional.empty();
        }
        Matcher matcher = MESSAGE_RETRY_DELAY.matcher(message);
        if (!matcher.find()) {
            return Optional.empty();
        }
        try {
            BigDecimal value = new BigDecimal(matcher.group(1));
            boolean milliseconds = matcher.group(2).toLowerCase().startsWith("m");
            BigDecimal nanos = value.movePointRight(milliseconds ? 6 : 9);
            return Optional.of(Duration.ofNanos(nanos.longValueExact()));
        } catch (ArithmeticException | NumberFormatException invalidDelay) {
            return Optional.empty();
        }
    }

    private static Optional<Duration> headerDelay(
            RateLimitException failure, String header, boolean milliseconds) {
        try {
            return failure.headers().values(header).stream()
                    .findFirst()
                    .map(String::trim)
                    .map(value -> Duration.ofNanos((long) (Double.parseDouble(value)
                            * (milliseconds ? 1_000_000d : 1_000_000_000d))))
                    .filter(delay -> !delay.isNegative());
        } catch (RuntimeException invalidHeader) {
            return Optional.empty();
        }
    }
}
