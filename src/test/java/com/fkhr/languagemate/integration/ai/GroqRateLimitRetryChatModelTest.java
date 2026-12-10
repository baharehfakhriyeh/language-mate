package com.fkhr.languagemate.integration.ai;

import com.openai.core.http.Headers;
import com.openai.errors.RateLimitException;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GroqRateLimitRetryChatModelTest {

    @Test
    void givenRateLimitThenSuccess_whenCalling_thenRetriesAndReturnsResponse() {
        ChatModel delegate = mock(ChatModel.class);
        RateLimitException rateLimit = rateLimitException("0");
        ChatResponse expected = mock(ChatResponse.class);
        when(delegate.call(any(Prompt.class))).thenThrow(rateLimit).thenReturn(expected);
        GroqRateLimitRetryChatModel model = new GroqRateLimitRetryChatModel(
                delegate, new GroqRateLimitRetryProperties(1, Duration.ofSeconds(2)));

        ChatResponse actual = model.call(new Prompt("Explain this sentence"));

        assertSame(expected, actual);
        verify(delegate, times(2)).call(any(Prompt.class));
    }

    @Test
    void givenRetryDelayInRateLimitMessage_whenCalling_thenUsesProviderSuggestedDelay() {
        ChatModel delegate = mock(ChatModel.class);
        RateLimitException rateLimit = rateLimitExceptionWithoutHeaders(
                "Rate limit reached. Please try again in 0.05s.");
        ChatResponse expected = mock(ChatResponse.class);
        when(delegate.call(any(Prompt.class))).thenThrow(rateLimit).thenReturn(expected);
        GroqRateLimitRetryChatModel model = new GroqRateLimitRetryChatModel(
                delegate, new GroqRateLimitRetryProperties(1, Duration.ofMillis(100)));

        ChatResponse actual = model.call(new Prompt("Explain this sentence"));

        assertSame(expected, actual);
        verify(delegate, times(2)).call(any(Prompt.class));
    }

    @Test
    void givenRateLimitAfterRetry_whenCalling_thenPropagatesRateLimitFailure() {
        ChatModel delegate = mock(ChatModel.class);
        RateLimitException rateLimit = rateLimitException("0");
        when(delegate.call(any(Prompt.class))).thenThrow(rateLimit);
        GroqRateLimitRetryChatModel model = new GroqRateLimitRetryChatModel(
                delegate, new GroqRateLimitRetryProperties(1, Duration.ofSeconds(2)));

        assertSame(rateLimit, assertThrows(RateLimitException.class,
                () -> model.call(new Prompt("Explain this sentence"))));
        verify(delegate, times(2)).call(any(Prompt.class));
    }

    @Test
    void givenRetryDelayBeyondConfiguredWait_whenCalling_thenDoesNotRetry() {
        ChatModel delegate = mock(ChatModel.class);
        RateLimitException rateLimit = rateLimitException("10000");
        when(delegate.call(any(Prompt.class))).thenThrow(rateLimit);
        GroqRateLimitRetryChatModel model = new GroqRateLimitRetryChatModel(
                delegate, new GroqRateLimitRetryProperties(2, Duration.ofMillis(100)));

        assertSame(rateLimit, assertThrows(RateLimitException.class,
                () -> model.call(new Prompt("Explain this sentence"))));
        verify(delegate).call(any(Prompt.class));
    }

    @Test
    void givenNonRateLimitFailure_whenCalling_thenDoesNotRetry() {
        ChatModel delegate = mock(ChatModel.class);
        IllegalStateException failure = new IllegalStateException("provider unavailable");
        when(delegate.call(any(Prompt.class))).thenThrow(failure);
        GroqRateLimitRetryChatModel model = new GroqRateLimitRetryChatModel(
                delegate, new GroqRateLimitRetryProperties(2, Duration.ofSeconds(2)));

        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> model.call(new Prompt("Explain this sentence"))));
        verify(delegate).call(any(Prompt.class));
    }

    private RateLimitException rateLimitException(String retryAfterMillis) {
        RateLimitException exception = mock(RateLimitException.class);
        Headers headers = mock(Headers.class);
        when(exception.headers()).thenReturn(headers);
        when(headers.values("retry-after-ms")).thenReturn(List.of(retryAfterMillis));
        when(headers.values("retry-after")).thenReturn(List.of());
        return exception;
    }

    private RateLimitException rateLimitExceptionWithoutHeaders(String message) {
        RateLimitException exception = mock(RateLimitException.class);
        Headers headers = mock(Headers.class);
        when(exception.headers()).thenReturn(headers);
        when(exception.getMessage()).thenReturn(message);
        when(headers.values("retry-after-ms")).thenReturn(List.of());
        when(headers.values("retry-after")).thenReturn(List.of());
        return exception;
    }
}
