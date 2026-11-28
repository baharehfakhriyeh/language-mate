package com.fkhr.languagemate.integration.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "spring.ai")
public record AiProviderProperties(Google google, Openai openai) {

    public record Google(Genai genai) {
    }

    public record Genai(String apiKey, Chat chat, Embedding embedding) {
    }

    public record Chat(String model, Double temperature, Boolean replayReasoningContent) {
    }

    public record Embedding(EmbeddingText text) {
    }

    public record EmbeddingText(String model, int dimensions) {
    }

    public record Openai(String baseUrl, String apiKey, Chat chat) {
    }
}
