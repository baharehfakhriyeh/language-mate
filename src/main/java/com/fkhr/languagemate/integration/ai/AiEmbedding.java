package com.fkhr.languagemate.integration.ai;

import org.springframework.ai.embedding.EmbeddingModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class AiEmbedding {

    private static final Logger LOGGER = LoggerFactory.getLogger(AiEmbedding.class);
    private final EmbeddingModel embeddingModel;
    private final int expectedEmbeddingDimensions;
    private final String embeddingModelName;

    public AiEmbedding(EmbeddingModel embeddingModel, AiProviderProperties properties) {
        this.embeddingModel = Objects.requireNonNull(embeddingModel, "EmbeddingModel must not be null");
        this.expectedEmbeddingDimensions = expectedEmbeddingDimensions(properties);
        this.embeddingModelName = embeddingModelName(properties);
    }

    public String modelName() {
        return embeddingModelName;
    }

    private static String embeddingModelName(AiProviderProperties properties) {
        try {
            String model = properties.google().genai().embedding().text().model();
            if (model == null || model.isBlank()) {
                throw new IllegalArgumentException("Embedding model name must not be blank");
            }
            return model;
        } catch (RuntimeException exception) {
            throw AiProviderException.configurationInvalid("Gemini", "embedding");
        }
    }

    private static int expectedEmbeddingDimensions(AiProviderProperties properties) {
        try {
            int dimensions = properties.google().genai().embedding().text().dimensions();
            if (dimensions <= 0) {
                throw new IllegalArgumentException("Embedding dimensions must be positive");
            }
            return dimensions;
        } catch (RuntimeException exception) {
            throw AiProviderException.configurationInvalid("Gemini", "embedding");
        }
    }

    public float[] embed(String input) {
        Objects.requireNonNull(input, "Embedding input must not be null");
        float[] result;
        try {
            result = embeddingModel.embed(input);
        } catch (AiProviderException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.debug("Gemini embedding request failed", exception);
            throw AiProviderException.requestFailed("Gemini", "embedding");
        }
        if (result == null) {
            throw AiProviderException.invalidResponse("Gemini", "embedding", "the embedding vector was missing");
        }
        if (result.length != expectedEmbeddingDimensions) {
            throw AiProviderException.invalidResponse("Gemini", "embedding",
                    "expected %d dimensions but received %d".formatted(expectedEmbeddingDimensions, result.length));
        }
        return result;
    }
}
