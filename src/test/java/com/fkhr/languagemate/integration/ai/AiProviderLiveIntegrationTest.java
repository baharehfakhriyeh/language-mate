package com.fkhr.languagemate.integration.ai;

import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.fkhr.languagemate.LanguageMateApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(classes = LanguageMateApplication.class)
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "languagemate.ai.live", matches = "true")
@EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
@EnabledIfEnvironmentVariable(named = "GROQ_API_KEY", matches = ".+")
class AiProviderLiveIntegrationTest {

    @Autowired
    private AiChatClientProvider chatClientProvider;

    @Autowired
    private EmbeddingModel embeddingModel;

    @Test
    void givenConfiguredProviders_whenCallingLiveModels_thenReturnsChatAndGeminiEmbedding() {
        String prompt = "Reply with the single word 'ready'.";

        String geminiReply = chatClientProvider.clientFor(SettingsManagement.ChatProvider.GEMINI)
                .prompt().user(prompt).call().content();
        String groqReply = chatClientProvider.clientFor(SettingsManagement.ChatProvider.GROQ)
                .prompt().user(prompt).call().content();
        float[] embedding = embeddingModel.embed("Language learning test phrase.");

        assertFalse(geminiReply == null || geminiReply.isBlank(), "Gemini should return a response");
        assertFalse(groqReply == null || groqReply.isBlank(), "Groq should return a response");
        assertEquals(3072, embedding.length, "Gemini embedding should have 3072 dimensions");
    }
}
