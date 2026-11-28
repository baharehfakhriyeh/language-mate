package com.fkhr.languagemate.integration.ai;

import com.fkhr.languagemate.application.settings.SettingsManagement.ChatProvider;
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
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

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
                    "spring.ai.openai.base-url=https://api.groq.com/openai/v1",
                    "spring.ai.openai.api-key=test-groq-key",
                    "spring.ai.openai.chat.model=test-groq-model",
                    "spring.ai.openai.chat.temperature=0.2",
                    "spring.ai.openai.chat.replay-reasoning-content=false");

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
        });
    }

    @Test
    void rejectsNullProvider() {
        contextRunner.run(context -> {
            AiChatClientProvider provider = context.getBean(AiChatClientProvider.class);

            assertThrows(NullPointerException.class, () -> provider.clientFor(null));
        });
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

    @Configuration(proxyBeanMethods = false)
    @Import(AiChatClientProvider.class)
    static class AiProviderTestConfiguration {
    }
}
