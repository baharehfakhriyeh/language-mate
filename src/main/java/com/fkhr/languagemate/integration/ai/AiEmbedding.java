package com.fkhr.languagemate.integration.ai;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;

@Component
public class AiEmbedding {
    private final EmbeddingModel embeddingModel;
    private final int expectedEmbeddingDimensions;

    public AiEmbedding(EmbeddingModel embeddingModel, AiProviderProperties properties) {
        this.embeddingModel = embeddingModel;
        this.expectedEmbeddingDimensions = properties.google().genai().embedding().text().dimensions();
    }

    public float[] embed(String input) {
        float[] result = embeddingModel.embed(input);
        if (result.length != expectedEmbeddingDimensions) {
            throw new IllegalStateException(
                    String.format("Invalid embedding dimensions: expected %d but received %d.",
                            expectedEmbeddingDimensions, result.length));
        }
        return result;
    }
}
