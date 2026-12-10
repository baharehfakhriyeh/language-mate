package com.fkhr.languagemate.integration.ai;

import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.google.genai.Client;
import com.google.genai.errors.ApiException;
import com.openai.errors.OpenAIServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
@EnableConfigurationProperties({AiProviderProperties.class, GroqRateLimitRetryProperties.class})
public class AiChatClientProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(AiChatClientProvider.class);

    private final ChatClient geminiChatClient;
    private final ChatClient groqChatClient;

    @Autowired
    public AiChatClientProvider(AiProviderProperties properties, GroqRateLimitRetryProperties retryProperties) {
        this(createGeminiChatModel(properties),
                new GroqRateLimitRetryChatModel(createGroqChatModel(properties), retryProperties));
    }

    AiChatClientProvider(ChatModel geminiChatModel, ChatModel groqChatModel) {
        this.geminiChatClient = createChatClient(geminiChatModel, "Gemini");
        this.groqChatClient = createChatClient(groqChatModel, "Groq");
    }

    public ChatClient clientFor(SettingsManagement.ChatProvider provider) {
        return switch (Objects.requireNonNull(provider, "Chat provider must not be null")) {
            case GEMINI -> geminiChatClient;
            case GROQ -> groqChatClient;
        };
    }

    private static ChatClient createChatClient(ChatModel model, String provider) {
        return ChatClient.builder(model)
                .defaultAdvisors(new ProviderFailureAdvisor(provider))
                .build();
    }

    private static ChatModel createGeminiChatModel(AiProviderProperties properties) {
        try {
            AiProviderProperties.Genai genai = properties.google().genai();
            Client geminiClient = Client.builder()
                    .apiKey(genai.apiKey())
                    .build();
            return GoogleGenAiChatModel.builder()
                    .genAiClient(geminiClient)
                    .options(GoogleGenAiChatOptions.builder()
                            .model(genai.chat().model())
                            .temperature(genai.chat().temperature())
                            .build())
                    .build();
        } catch (RuntimeException exception) {
            throw AiProviderException.configurationInvalid("Gemini", "chat");
        }
    }

    private static ChatModel createGroqChatModel(AiProviderProperties properties) {
        try {
            AiProviderProperties.Openai openai = properties.openai();
            AiProviderProperties.Chat chatProperties = openai.chat();
            return OpenAiChatModel.builder()
                    .options(OpenAiChatOptions.builder()
                            .baseUrl(openai.baseUrl())
                            .apiKey(openai.apiKey())
                            .model(chatProperties.model())
                            .temperature(chatProperties.temperature())
                            .replayReasoningContent(chatProperties.replayReasoningContent())
                            .build())
                    .build();
        } catch (RuntimeException exception) {
            throw AiProviderException.configurationInvalid("Groq", "chat");
        }
    }

    private static final class ProviderFailureAdvisor implements CallAdvisor {

        private final String provider;

        private ProviderFailureAdvisor(String provider) {
            this.provider = provider;
        }

        @Override
        public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
            try {
                return chain.nextCall(request);
            } catch (AiProviderException exception) {
                throw exception;
            } catch (RuntimeException exception) {
                LOGGER.debug("{} chat request failed with provider exception", provider, exception);
                Throwable rootCause = rootCause(exception);
                if (rootCause instanceof ApiException apiException) {
                    LOGGER.warn("{} chat request failed; exceptionClass={}, rootCauseClass={}, "
                                    + "providerStatus={}, providerCode={}",
                            provider, exception.getClass().getName(), rootCause.getClass().getName(),
                            apiException.status(), apiException.code());
                } else if (rootCause instanceof OpenAIServiceException openAiException) {
                    LOGGER.warn("{} chat request failed; exceptionClass={}, rootCauseClass={}, "
                                    + "providerHttpStatus={}, providerErrorType={}, providerErrorCode={}",
                            provider, exception.getClass().getName(), rootCause.getClass().getName(),
                            openAiException.statusCode(), openAiException.type().orElse("n/a"),
                            openAiException.code().orElse("n/a"));
                } else {
                    LOGGER.warn("{} chat request failed; exceptionClass={}, rootCauseClass={}",
                            provider, exception.getClass().getName(), rootCause.getClass().getName());
                }
                throw AiProviderException.requestFailed(provider, "chat", exception);
            }
        }

        private static Throwable rootCause(Throwable failure) {
            Throwable root = failure;
            while (root.getCause() != null && root.getCause() != root) {
                root = root.getCause();
            }
            return root;
        }

        @Override
        public String getName() {
            return "AI provider failure handler";
        }

        @Override
        public int getOrder() {
            return Ordered.LOWEST_PRECEDENCE - 1;
        }
    }

}
