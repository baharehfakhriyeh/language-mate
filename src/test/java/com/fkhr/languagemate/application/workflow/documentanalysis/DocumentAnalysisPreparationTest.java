package com.fkhr.languagemate.application.workflow.documentanalysis;

import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;
import com.fkhr.languagemate.application.settings.SettingsManagement.ChatProvider;
import com.fkhr.languagemate.document.processing.PreparedDocumentChunk;
import com.fkhr.languagemate.integration.ai.AiChatClientProvider;
import com.fkhr.languagemate.integration.ai.AiEmbedding;
import com.fkhr.languagemate.integration.ai.AiProviderException;
import com.fkhr.languagemate.integration.ai.AiProviderProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.embedding.EmbeddingModel;

import java.util.List;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DocumentAnalysisPreparationTest {

    @Test
    void givenValidAnalysis_whenPreparing_thenEmbedsKnowledgeAndChunksAndPreservesMetadata() {
        EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
        when(embeddingModel.embed(anyString())).thenReturn(validVector());
        DocumentAnalysisWorkflow workflow = workflow(embeddingModel);
        List<PreparedDocumentChunk> chunks = List.of(
                new PreparedDocumentChunk(0, "Das Haus ist groß.", 3, List.of(2)),
                new PreparedDocumentChunk(1, "Es hat zwei Zimmer.", 4, List.of(2)));
        DocumentAnalysisWorkflow.StructuredAnalysis analysis = new DocumentAnalysisWorkflow.StructuredAnalysis(
                List.of(new DocumentAnalysisWorkflow.VocabularyCandidate(
                        "Haus", " noun ", "das", "Häuser", List.of("house", " "), List.of("Das Haus."))),
                List.of(new DocumentAnalysisWorkflow.GrammarCandidate(
                        "Present tense", "Describes a current state.")));

        PreparedDocumentAnalysis prepared = workflow.prepare(
                analysis, chunks, new RuntimeSettingsSnapshot(1, ChatProvider.GEMINI));

        assertEquals(1, prepared.languageId());
        assertEquals("NOUN", prepared.vocabulary().getFirst().wordType());
        assertEquals(List.of("house"), prepared.vocabulary().getFirst().translations());
        assertEquals(List.of("Das Haus."), prepared.vocabulary().getFirst().examples());
        assertEquals("gemini-embedding-001", prepared.vocabulary().getFirst().embeddingModel());
        assertEquals(3072, prepared.grammar().getFirst().embedding().length);
        assertEquals(0.25f, prepared.grammar().getFirst().embedding()[0]);
        assertEquals(0.75f, prepared.grammar().getFirst().embedding()[1]);
        assertEquals(0, prepared.chunks().getFirst().source().chunkIndex());
        assertEquals(3, prepared.chunks().getFirst().source().pageNumber());
        assertEquals(List.of(2), prepared.chunks().getFirst().source().lessonNumbers());
        assertEquals(1, prepared.chunks().getLast().source().chunkIndex());

        ArgumentCaptor<String> inputs = ArgumentCaptor.forClass(String.class);
        verify(embeddingModel, times(4)).embed(inputs.capture());
        assertEquals(List.of(
                "Word: Haus\nTranslations: house\nArticle: das\nPlural form: Häuser",
                "Title: Present tense\nExplanation: Describes a current state.",
                "Das Haus ist groß.",
                "Es hat zwei Zimmer."), inputs.getAllValues());
    }

    @Test
    void givenUnsupportedWordType_whenPreparing_thenRejectsBeforeEmbedding() {
        EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
        DocumentAnalysisWorkflow workflow = workflow(embeddingModel);
        var analysis = analysis(new DocumentAnalysisWorkflow.VocabularyCandidate(
                "Haus", "PRONOUN", null, null, List.of("house"), null));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> workflow.prepare(analysis, validChunks(), germanSnapshot()));

        assertTrue(exception.getMessage().contains("unsupported word type"));
        verifyNoInteractions(embeddingModel);
    }

    @Test
    void givenVocabularyWithoutNonEmptyTranslation_whenPreparing_thenRejectsBeforeEmbedding() {
        EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
        DocumentAnalysisWorkflow workflow = workflow(embeddingModel);
        var analysis = analysis(new DocumentAnalysisWorkflow.VocabularyCandidate(
                "Haus", "NOUN", null, null, Arrays.asList(" ", null), null));

        assertThrows(IllegalArgumentException.class,
                () -> workflow.prepare(analysis, validChunks(), germanSnapshot()));

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void givenMissingGrammarExplanation_whenPreparing_thenRejectsBeforeEmbedding() {
        EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
        DocumentAnalysisWorkflow workflow = workflow(embeddingModel);
        var analysis = new DocumentAnalysisWorkflow.StructuredAnalysis(List.of(),
                List.of(new DocumentAnalysisWorkflow.GrammarCandidate("Present tense", " ")));

        assertThrows(IllegalArgumentException.class,
                () -> workflow.prepare(analysis, validChunks(), germanSnapshot()));

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void givenIncompleteAnalysisOrNoChunks_whenPreparing_thenRejectsWithoutEmbedding() {
        EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
        DocumentAnalysisWorkflow workflow = workflow(embeddingModel);

        assertThrows(IllegalArgumentException.class,
                () -> workflow.prepare(null, validChunks(), germanSnapshot()));
        assertThrows(IllegalArgumentException.class,
                () -> workflow.prepare(new DocumentAnalysisWorkflow.StructuredAnalysis(List.of(), List.of()),
                        List.of(), germanSnapshot()));
        assertThrows(IllegalArgumentException.class,
                () -> workflow.prepare(new DocumentAnalysisWorkflow.StructuredAnalysis(null, List.of()),
                        validChunks(), germanSnapshot()));

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void givenUnsupportedLearningLanguage_whenPreparing_thenRejectsBeforeEmbedding() {
        EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
        DocumentAnalysisWorkflow workflow = workflow(embeddingModel);

        assertThrows(IllegalArgumentException.class,
                () -> workflow.prepare(analysis(null), validChunks(),
                        new RuntimeSettingsSnapshot(99, ChatProvider.GEMINI)));

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void givenEmbeddingModelReturnsWrongDimension_whenPreparing_thenRejectsWithoutPreparedResult() {
        EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
        when(embeddingModel.embed(anyString())).thenReturn(new float[]{0.5f});
        DocumentAnalysisWorkflow workflow = workflow(embeddingModel);

        AiProviderException exception = assertThrows(AiProviderException.class,
                () -> workflow.prepare(analysis(null), validChunks(), germanSnapshot()));

        assertEquals(AiProviderException.FailureType.INVALID_RESPONSE, exception.failureType());
    }

    @Test
    void givenEmbeddingModelReturnsNoVector_whenPreparing_thenRejectsWithoutPreparedResult() {
        EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
        when(embeddingModel.embed(anyString())).thenReturn(null);
        DocumentAnalysisWorkflow workflow = workflow(embeddingModel);

        AiProviderException exception = assertThrows(AiProviderException.class,
                () -> workflow.prepare(analysis(null), validChunks(), germanSnapshot()));

        assertEquals(AiProviderException.FailureType.INVALID_RESPONSE, exception.failureType());
    }

    @Test
    void givenEmbeddingProviderFails_whenPreparing_thenDoesNotReturnPartialResult() {
        EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
        when(embeddingModel.embed(anyString())).thenReturn(validVector())
                .thenThrow(new IllegalStateException("offline"));
        DocumentAnalysisWorkflow workflow = workflow(embeddingModel);

        AiProviderException exception = assertThrows(AiProviderException.class,
                () -> workflow.prepare(analysis(new DocumentAnalysisWorkflow.VocabularyCandidate(
                                "Haus", "NOUN", null, null, List.of("house"), null)),
                        validChunks(), germanSnapshot()));

        assertEquals(AiProviderException.FailureType.REQUEST_FAILED, exception.failureType());
        verify(embeddingModel, times(2)).embed(anyString());
    }

    private DocumentAnalysisWorkflow workflow(EmbeddingModel embeddingModel) {
        AiProviderProperties properties = new AiProviderProperties(
                new AiProviderProperties.Google(new AiProviderProperties.Genai(
                        "test-key", null, new AiProviderProperties.Embedding(
                        new AiProviderProperties.EmbeddingText("gemini-embedding-001", 3072)))), null);
        return new DocumentAnalysisWorkflow(mock(AiChatClientProvider.class),
                new AiEmbedding(embeddingModel, properties));
    }

    private DocumentAnalysisWorkflow.StructuredAnalysis analysis(
            DocumentAnalysisWorkflow.VocabularyCandidate vocabulary) {
        return new DocumentAnalysisWorkflow.StructuredAnalysis(
                vocabulary == null ? List.of() : List.of(vocabulary), List.of());
    }

    private List<PreparedDocumentChunk> validChunks() {
        return List.of(new PreparedDocumentChunk(0, "Prepared text", null, null));
    }

    private RuntimeSettingsSnapshot germanSnapshot() {
        return new RuntimeSettingsSnapshot(1, ChatProvider.GEMINI);
    }

    private float[] validVector() {
        float[] vector = new float[3072];
        vector[0] = 0.25f;
        vector[1] = 0.75f;
        return vector;
    }
}
