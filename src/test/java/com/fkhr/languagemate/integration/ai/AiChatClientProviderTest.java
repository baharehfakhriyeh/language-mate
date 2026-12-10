package com.fkhr.languagemate.integration.ai;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fkhr.languagemate.application.settings.SettingsManagement.ChatProvider;
import com.google.genai.errors.ApiException;
import com.openai.errors.BadRequestException;
import com.openai.errors.OpenAIServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

class AiChatClientProviderTest {

    private ChatModel geminiChatModel;
    private ChatModel groqChatModel;
    private AiChatClientProvider provider;

    @BeforeEach
    void setUp() {
        geminiChatModel = mock(ChatModel.class);
        groqChatModel = mock(ChatModel.class);
        when(geminiChatModel.getOptions()).thenReturn(
                GoogleGenAiChatOptions.builder().model("test-gemini-model").build());
        when(groqChatModel.getOptions()).thenReturn(OpenAiChatOptions.builder()
                .baseUrl("https://api.groq.com/openai/v1")
                .apiKey("test-groq-key")
                .model("test-groq-model")
                .build());
        provider = new AiChatClientProvider(geminiChatModel, groqChatModel);
    }

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(AiProviderTestConfiguration.class)
            .withPropertyValues(
                    "spring.ai.chat.client.enabled=false",
                    "spring.ai.google.genai.api-key=test-gemini-key",
                    "spring.ai.google.genai.chat.model=test-gemini-model",
                    "spring.ai.google.genai.chat.temperature=0.1",
                    "spring.ai.google.genai.chat.replay-reasoning-content=false",
                    "spring.ai.google.genai.embedding.text.model=test-embedding-model",
                    "spring.ai.google.genai.embedding.text.dimensions=3072",
                    "spring.ai.openai.base-url=https://api.groq.com/openai/v1",
                    "spring.ai.openai.api-key=test-groq-key",
                    "spring.ai.openai.chat.model=test-groq-model",
                    "spring.ai.openai.chat.temperature=0.2",
                    "spring.ai.openai.chat.replay-reasoning-content=false",
                    "languagemate.ai.groq.retry.max-retries=2",
                    "languagemate.ai.groq.retry.max-wait=20s");

    @Test
    void geminiProviderSendsPromptToGeminiModel() {
        ChatResponse expectedResponse = response("Gemini response");
        when(geminiChatModel.call(any(Prompt.class))).thenReturn(expectedResponse);

        ChatResponse response = complete(provider.clientFor(ChatProvider.GEMINI), "Explain this sentence");

        assertSame(expectedResponse, response);
        verify(geminiChatModel).call(any(Prompt.class));
        verifyNoInteractions(groqChatModel);
    }

    @Test
    void groqProviderSendsPromptToGroqModel() {
        ChatResponse expectedResponse = response("Groq response");
        when(groqChatModel.call(any(Prompt.class))).thenReturn(expectedResponse);

        ChatResponse response = complete(provider.clientFor(ChatProvider.GROQ), "Explain this sentence");

        assertSame(expectedResponse, response);
        verify(groqChatModel).call(any(Prompt.class));
        verifyNoInteractions(geminiChatModel);
    }

    @Test
    void wrapsGeminiChatFailureWithoutExposingProviderDetails() {
        String fakeCredential = "test-gemini-secret";
        RuntimeException geminiChatModelFailure =
                new RuntimeException("401 Unauthorized apiKey=" + fakeCredential);
        when(geminiChatModel.call(any(Prompt.class)))
                .thenThrow(geminiChatModelFailure);

        AiProviderException exception = assertThrows(AiProviderException.class,
                () -> complete(provider.clientFor(ChatProvider.GEMINI), "Explain this sentence"));

        assertEquals(AiProviderException.FailureType.REQUEST_FAILED, exception.failureType());
        assertEquals("Gemini", exception.provider());
        assertEquals("chat", exception.operation());
        assertFalse(exception.getMessage().contains(fakeCredential));
        assertFalse(exception.toString().contains(fakeCredential));
        assertSame(geminiChatModelFailure, exception.getCause());
        verifyNoInteractions(groqChatModel);
    }

    @Test
    void givenGoogleApiFailure_whenCallingGemini_thenLogsProviderStatusWithoutSensitiveMessage() {
        ListAppender<ILoggingEvent> appender = attachProviderLogAppender();
        String sensitiveMessage = "quota response includes user document text and apiKey=test-secret";
        ApiException googleFailure = new ApiException(429, "RESOURCE_EXHAUSTED", sensitiveMessage);
        when(geminiChatModel.call(any(Prompt.class))).thenThrow(googleFailure);

        try {
            AiProviderException exception = assertThrows(AiProviderException.class,
                    () -> complete(provider.clientFor(ChatProvider.GEMINI), "private document content"));

            String warningMessages = warningMessages(appender);
            assertSame(googleFailure, exception.getCause());
            assertFalse(warningMessages.contains("test-secret"));
            assertFalse(warningMessages.contains("user document text"));
            assertFalse(warningMessages.contains("private document content"));
            assertTrue(warningMessages.contains("rootCauseClass=com.google.genai.errors.ApiException"));
            assertTrue(warningMessages.contains("providerStatus=RESOURCE_EXHAUSTED"));
            assertTrue(warningMessages.contains("providerCode=429"));
        } finally {
            detachProviderLogAppender(appender);
        }
    }

    @Test
    void givenOpenAiCompatibleApiFailure_whenCallingGroq_thenLogsSafeProviderDetails() {
        ListAppender<ILoggingEvent> appender = attachProviderLogAppender();
        OpenAIServiceException providerFailure = mock(BadRequestException.class);
        when(providerFailure.statusCode()).thenReturn(400);
        when(providerFailure.type()).thenReturn(Optional.of("invalid_request_error"));
        when(providerFailure.code()).thenReturn(Optional.of("tool_use_failed"));
        when(groqChatModel.call(any(Prompt.class))).thenThrow(providerFailure);

        try {
            AiProviderException exception = assertThrows(AiProviderException.class,
                    () -> complete(provider.clientFor(ChatProvider.GROQ), "private document content"));

            String warningMessages = warningMessages(appender);
            assertSame(providerFailure, exception.getCause());
            assertFalse(warningMessages.contains("private document content"));
            assertTrue(warningMessages.contains("rootCauseClass=com.openai.errors.BadRequestException"));
            assertTrue(warningMessages.contains("providerHttpStatus=400"));
            assertTrue(warningMessages.contains("providerErrorType=invalid_request_error"));
            assertTrue(warningMessages.contains("providerErrorCode=tool_use_failed"));
        } finally {
            detachProviderLogAppender(appender);
        }
    }

    private ListAppender<ILoggingEvent> attachProviderLogAppender() {
        Logger logger = (Logger) LoggerFactory.getLogger(AiChatClientProvider.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.setContext(logger.getLoggerContext());
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private void detachProviderLogAppender(ListAppender<ILoggingEvent> appender) {
        Logger logger = (Logger) LoggerFactory.getLogger(AiChatClientProvider.class);
        logger.detachAppender(appender);
        appender.stop();
    }

    private String warningMessages(ListAppender<ILoggingEvent> appender) {
        return appender.list.stream()
                .filter(event -> event.getLevel().equals(Level.WARN))
                .map(ILoggingEvent::getFormattedMessage)
                .collect(Collectors.joining(System.lineSeparator()));
    }

    @Test
    void wrapsGroqChatFailureWithoutExposingProviderDetails() {
        String fakeCredential = "test-groq-secret";
        RuntimeException groqChatModelFailure =
                new RuntimeException("429 rate limit Authorization=Bearer " + fakeCredential);
        when(groqChatModel.call(any(Prompt.class)))
                .thenThrow(groqChatModelFailure);

        AiProviderException exception = assertThrows(AiProviderException.class,
                () -> complete(provider.clientFor(ChatProvider.GROQ), "Explain this sentence"));

        assertEquals(AiProviderException.FailureType.REQUEST_FAILED, exception.failureType());
        assertEquals("Groq", exception.provider());
        assertEquals("chat", exception.operation());
        assertFalse(exception.getMessage().contains(fakeCredential));
        assertFalse(exception.toString().contains(fakeCredential));
        assertSame(groqChatModelFailure, exception.getCause());
        verifyNoInteractions(geminiChatModel);
    }

    @Test
    void rejectsMissingProviderConfigurationWithSafeFailure() {
        AiProviderException exception = assertThrows(AiProviderException.class,
                () -> new AiChatClientProvider(new AiProviderProperties(null, null),
                        new GroqRateLimitRetryProperties(2, Duration.ofSeconds(20))));

        assertEquals(AiProviderException.FailureType.CONFIGURATION_INVALID, exception.failureType());
        assertEquals("Gemini", exception.provider());
        assertEquals("chat", exception.operation());
        assertFalse(exception.getMessage().contains("null"));
        assertNull(exception.getCause());
    }

    @Test
    void rejectsMissingGroqConfigurationWithSafeFailure() {
        AiProviderProperties properties = new AiProviderProperties(
                new AiProviderProperties.Google(
                        new AiProviderProperties.Genai(
                                "test-gemini-key",
                                new AiProviderProperties.Chat("test-gemini-model", 0.1, false),
                                null)),
                null);

        AiProviderException exception = assertThrows(AiProviderException.class,
                () -> new AiChatClientProvider(properties,
                        new GroqRateLimitRetryProperties(2, Duration.ofSeconds(20))));

        assertEquals(AiProviderException.FailureType.CONFIGURATION_INVALID, exception.failureType());
        assertEquals("Groq", exception.provider());
        assertEquals("chat", exception.operation());
        assertFalse(exception.getMessage().contains("test-gemini-key"));
        assertNull(exception.getCause());
    }

    @Test
    void clientSelectedAtRequestStartRemainsBoundToItsModel() {
        ChatResponse geminiResponse = response("Gemini response");
        ChatResponse groqResponse = response("Groq response");
        when(geminiChatModel.call(any(Prompt.class))).thenReturn(geminiResponse);
        when(groqChatModel.call(any(Prompt.class))).thenReturn(groqResponse);

        ChatClient selectedForGeminiRequest = provider.clientFor(ChatProvider.GEMINI);
        ChatClient selectedForLaterGroqRequest = provider.clientFor(ChatProvider.GROQ);

        assertSame(geminiResponse, complete(selectedForGeminiRequest, "First Gemini request"));
        assertSame(groqResponse, complete(selectedForLaterGroqRequest, "Groq request after provider change"));
        assertSame(geminiResponse, complete(selectedForGeminiRequest, "Continue captured Gemini request"));

        verify(geminiChatModel, org.mockito.Mockito.times(2)).call(any(Prompt.class));
        verify(groqChatModel).call(any(Prompt.class));
    }

    @Test
    void bindsProviderSettingsAndCreatesProviderSpecificClients() {
        contextRunner.run(context -> {
            assertNull(context.getStartupFailure());

            AiProviderProperties properties = context.getBean(AiProviderProperties.class);
            assertEquals("test-gemini-key", properties.google().genai().apiKey());
            assertEquals("test-gemini-model", properties.google().genai().chat().model());
            assertEquals(0.1, properties.google().genai().chat().temperature());
            assertEquals("test-embedding-model", properties.google().genai().embedding().text().model());
            assertEquals(3072, properties.google().genai().embedding().text().dimensions());
            assertEquals("https://api.groq.com/openai/v1", properties.openai().baseUrl());
            assertEquals("test-groq-key", properties.openai().apiKey());
            assertEquals("test-groq-model", properties.openai().chat().model());
            assertEquals(0.2, properties.openai().chat().temperature());
            assertEquals(false, properties.openai().chat().replayReasoningContent());

            AiChatClientProvider provider = context.getBean(AiChatClientProvider.class);
            ChatClient geminiClient = provider.clientFor(ChatProvider.GEMINI);
            ChatClient groqClient = provider.clientFor(ChatProvider.GROQ);

            assertNotNull(geminiClient);
            assertNotNull(groqClient);
            assertNotSame(geminiClient, groqClient);
            assertSame(geminiClient, provider.clientFor(ChatProvider.GEMINI));
            assertSame(groqClient, provider.clientFor(ChatProvider.GROQ));

            EmbeddingModel embeddingModel = context.getBean(EmbeddingModel.class);
            when(embeddingModel.embed("test embedding")).thenReturn(new float[3072]);
            assertEquals(3072, context.getBean(AiEmbedding.class).embed("test embedding").length);
        });
    }

    @Test
    void rejectsNullProvider() {
        contextRunner.run(context -> {
            AiChatClientProvider provider = context.getBean(AiChatClientProvider.class);

            assertThrows(NullPointerException.class, () -> provider.clientFor(null));
        });
    }

    @Test
    void returnsStructuredResponseForValidJson() {
        when(geminiChatModel.call(any(Prompt.class))).thenReturn(response("""
                {"word":"Haus","translation":"house"}
                """));

        StructuredReply result = provider.clientFor(ChatProvider.GEMINI)
                .prompt()
                .user("Translate the German word Haus.")
                .call()
                .entity(StructuredReply.class);

        assertNotNull(result);
        assertEquals("Haus", result.word());
        assertEquals("house", result.translation());
        verify(geminiChatModel).call(any(Prompt.class));
        verifyNoInteractions(groqChatModel);
    }

    @Test
    void retriesWhenStructuredOutputIsIncompleteAndReturnsCorrectedResult() {
        when(geminiChatModel.call(any(Prompt.class))).thenReturn(
                response("{\"word\":\"Haus\"}"),
                response("{\"word\":\"Haus\",\"translation\":\"house\"}"));

        StructuredReply result = provider.clientFor(ChatProvider.GEMINI)
                .prompt()
                .user("Translate the German word Haus.")
                .call()
                .entity(StructuredReply.class, spec -> spec.validateSchema());

        assertNotNull(result);
        assertEquals("Haus", result.word());
        assertEquals("house", result.translation());
        verify(geminiChatModel, org.mockito.Mockito.times(2)).call(any(Prompt.class));
        verifyNoInteractions(groqChatModel);
    }

    @Test
    void rejectsMalformedStructuredOutput() {
        when(geminiChatModel.call(any(Prompt.class))).thenReturn(response("not valid JSON"));

        assertThrows(RuntimeException.class, () -> provider.clientFor(ChatProvider.GEMINI)
                .prompt()
                .user("Translate the German word Haus.")
                .call()
                .entity(StructuredReply.class));

        verify(geminiChatModel).call(any(Prompt.class));
    }

    @Test
    void failsWhenStructuredOutputIsMissing() {
        when(geminiChatModel.call(any(Prompt.class))).thenReturn(response(""));

        assertThrows(RuntimeException.class, () -> provider.clientFor(ChatProvider.GEMINI)
                .prompt()
                .user("Translate the German word Haus.")
                .call()
                .entity(StructuredReply.class));

        verify(geminiChatModel).call(any(Prompt.class));
    }

    private ChatResponse complete(ChatClient chatClient, String userText) {
        return chatClient.prompt()
                .user(userText)
                .call()
                .chatResponse();
    }

    private ChatResponse response(String text) {
        return new ChatResponse(
                List.of(new Generation(new AssistantMessage(text))),
                ChatResponseMetadata.builder().usage(new DefaultUsage(0, 0, 0)).build());
    }

    record StructuredReply(String word, String translation) {
    }

    @Configuration(proxyBeanMethods = false)
    @Import({AiChatClientProvider.class, AiEmbedding.class})
    static class AiProviderTestConfiguration {

        @Bean
        EmbeddingModel embeddingModel() {
            return mock(EmbeddingModel.class);
        }
    }
}
