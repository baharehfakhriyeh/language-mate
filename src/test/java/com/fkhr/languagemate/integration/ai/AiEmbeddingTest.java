package com.fkhr.languagemate.integration.ai;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class AiEmbeddingTest {
    public static final int EMBEDDING_DIMENSIONS = 3072;
    private EmbeddingModel embeddingModel;
    private AiEmbedding aiEmbedding;

    @BeforeEach
    void setUp(){
        embeddingModel = mock(EmbeddingModel.class);
        aiEmbedding = new AiEmbedding(embeddingModel, propertiesWithDimensions(EMBEDDING_DIMENSIONS));
    }

    @Test
    void givenStringInput_WhenEmbeddingSuccessfully_ThenReturnVector(){
        String input = "This is a test";
        float[] expectedResult = new float[EMBEDDING_DIMENSIONS];
        when(embeddingModel.embed(input)).thenReturn(expectedResult);
        float[] result = aiEmbedding.embed(input);
        assertArrayEquals(result, expectedResult);
    }

    @Test
    void givenStringInput_WhenEmbeddingDimensionsAreInvalid_ThenThrowException(){
        String input = "This is a test";
        float[] invalidVector = new float[768];
        when(embeddingModel.embed(input)).thenReturn(invalidVector);
        IllegalStateException exception = assertThrows(IllegalStateException.class, ()->aiEmbedding.embed(input));
        assertTrue(exception.getMessage().contains(String.valueOf(EMBEDDING_DIMENSIONS)));
        assertTrue(exception.getMessage().contains("768"));
    }

    @Test
    void givenStringInput_WhenEmbeddingProviderFails_ThenPropagateProviderException(){
        String input = "This is a test";
        RuntimeException providerFailure = new RuntimeException("Gemini unavailable");
        when(embeddingModel.embed(input)).thenThrow(providerFailure);

        RuntimeException exception = assertThrows(RuntimeException.class, () -> aiEmbedding.embed(input));

        assertSame(providerFailure, exception);
        verify(embeddingModel).embed(input);
    }

    private AiProviderProperties propertiesWithDimensions(int dimensions) {
        return new AiProviderProperties(
                new AiProviderProperties.Google(
                        new AiProviderProperties.Genai(
                                null,
                                null,
                                new AiProviderProperties.Embedding(
                                        new AiProviderProperties.EmbeddingText(null, dimensions)))),
                null);
    }
}
