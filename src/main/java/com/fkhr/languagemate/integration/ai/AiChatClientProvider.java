package com.fkhr.languagemate.integration.ai;

import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.google.genai.Client;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
@EnableConfigurationProperties(AiProviderProperties.class)
public class AiChatClientProvider {

    private final ChatClient geminiChatClient;
    private final ChatClient groqChatClient;

    @Autowired
    public AiChatClientProvider(AiProviderProperties properties) {
        this(createGeminiChatModel(properties.google().genai()),
                createGroqChatModel(properties.openai()));
    }

    AiChatClientProvider(ChatModel geminiChatModel, ChatModel groqChatModel) {
        this.geminiChatClient = ChatClient.builder(geminiChatModel).build();
        this.groqChatClient = ChatClient.builder(groqChatModel).build();
    }

    public ChatClient clientFor(SettingsManagement.ChatProvider provider) {
        return switch (Objects.requireNonNull(provider, "Chat provider must not be null")) {
            case GEMINI -> geminiChatClient;
            case GROQ -> groqChatClient;
        };
    }

    private static ChatModel createGeminiChatModel(AiProviderProperties.Genai properties) {
        Client geminiClient = Client.builder()
                .apiKey(properties.apiKey())
                .build();
        return GoogleGenAiChatModel.builder()
                .genAiClient(geminiClient)
                .options(GoogleGenAiChatOptions.builder()
                        .model(properties.chat().model())
                        .temperature(properties.chat().temperature())
                        .build())
                .build();
    }

    private static ChatModel createGroqChatModel(AiProviderProperties.Openai properties) {
        AiProviderProperties.Chat chatProperties = properties.chat();
        return OpenAiChatModel.builder()
                .options(OpenAiChatOptions.builder()
                        .baseUrl(properties.baseUrl())
                        .apiKey(properties.apiKey())
                        .model(chatProperties.model())
                        .temperature(chatProperties.temperature())
                        .replayReasoningContent(chatProperties.replayReasoningContent())
                        .build())
                .build();
    }

}
