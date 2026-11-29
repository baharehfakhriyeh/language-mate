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
    public static final String EMBEDDING_MODEL_NAME = "gemini-embedding-001";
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
    void givenConfiguredEmbeddingModel_whenModelNameRequested_thenReturnsConfiguredName() {
        assertEquals(EMBEDDING_MODEL_NAME, aiEmbedding.modelName());
    }

    @Test
    void givenStringInput_WhenEmbeddingDimensionsAreInvalid_ThenThrowException(){
        String input = "This is a test";
        float[] invalidVector = new float[768];
        when(embeddingModel.embed(input)).thenReturn(invalidVector);
        AiProviderException exception = assertThrows(AiProviderException.class, () -> aiEmbedding.embed(input));
        assertEquals(AiProviderException.FailureType.INVALID_RESPONSE, exception.failureType());
        assertTrue(exception.getMessage().contains(String.valueOf(EMBEDDING_DIMENSIONS)));
        assertTrue(exception.getMessage().contains("768"));
    }

    @Test
    void givenStringInput_WhenEmbeddingProviderFails_ThenThrowSafeStandardizedException(){
        String input = "This is a test";
        String fakeCredential = "test-gemini-secret";
        RuntimeException providerFailure = new RuntimeException("401 Unauthorized apiKey=" + fakeCredential);
        when(embeddingModel.embed(input)).thenThrow(providerFailure);

        AiProviderException exception = assertThrows(AiProviderException.class, () -> aiEmbedding.embed(input));

        assertEquals(AiProviderException.FailureType.REQUEST_FAILED, exception.failureType());
        assertEquals("Gemini", exception.provider());
        assertEquals("embedding", exception.operation());
        assertFalse(exception.getMessage().contains(fakeCredential));
        assertFalse(exception.toString().contains(fakeCredential));
        assertNull(exception.getCause());
        verify(embeddingModel).embed(input);
    }

    @Test
    void givenStringInput_WhenEmbeddingProviderReturnsNoVector_ThenThrowInvalidResponseException(){
        String input = "This is a test";
        when(embeddingModel.embed(input)).thenReturn(null);

        AiProviderException exception = assertThrows(AiProviderException.class, () -> aiEmbedding.embed(input));

        assertEquals(AiProviderException.FailureType.INVALID_RESPONSE, exception.failureType());
        assertTrue(exception.getMessage().contains("vector was missing"));
    }

    @Test
    void givenMissingEmbeddingConfiguration_WhenCreatingEmbeddingComponent_ThenThrowSafeConfigurationFailure(){
        AiProviderException exception = assertThrows(AiProviderException.class,
                () -> new AiEmbedding(embeddingModel, new AiProviderProperties(null, null)));

        assertEquals(AiProviderException.FailureType.CONFIGURATION_INVALID, exception.failureType());
        assertEquals("Gemini", exception.provider());
        assertEquals("embedding", exception.operation());
        assertNull(exception.getCause());
    }

    private AiProviderProperties propertiesWithDimensions(int dimensions) {
        return new AiProviderProperties(
                new AiProviderProperties.Google(
                        new AiProviderProperties.Genai(
                                null,
                                null,
                                new AiProviderProperties.Embedding(
                                        new AiProviderProperties.EmbeddingText(EMBEDDING_MODEL_NAME, dimensions)))),
                null);
    }
}
