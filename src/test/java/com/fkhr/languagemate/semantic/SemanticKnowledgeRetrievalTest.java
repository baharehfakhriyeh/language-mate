package com.fkhr.languagemate.semantic;

import com.fkhr.languagemate.integration.ai.AiEmbedding;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.semantic.repository.GrammarSemanticSearchRepository;
import com.fkhr.languagemate.semantic.repository.DocumentChunkSemanticSearchRepository;
import com.fkhr.languagemate.semantic.repository.VocabularySemanticSearchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SemanticKnowledgeRetrievalTest {

    private AiEmbedding aiEmbedding;
    private VocabularySemanticSearchRepository vocabularySearchRepository;
    private GrammarSemanticSearchRepository grammarSearchRepository;
    private DocumentChunkSemanticSearchRepository documentChunkSearchRepository;
    private SemanticKnowledgeRetrieval retrieval;

    @BeforeEach
    void setUp() {
        aiEmbedding = mock(AiEmbedding.class);
        vocabularySearchRepository = mock(VocabularySemanticSearchRepository.class);
        grammarSearchRepository = mock(GrammarSemanticSearchRepository.class);
        documentChunkSearchRepository = mock(DocumentChunkSemanticSearchRepository.class);
        retrieval = new SemanticKnowledgeRetrieval(
                aiEmbedding, vocabularySearchRepository, grammarSearchRepository, documentChunkSearchRepository);
    }

    @Test
    void givenVocabularyQueryAndFilters_whenSearchVocabulary_thenEmbedsAndReturnsMatchingKnowledge() {
        String query = "words for travelling";
        float[] embedding = {0.3f, 0.7f};
        List<Vocabulary> expected = List.of(new Vocabulary(
                7L, 2, 3L, 19L, "die Reise", "die reise", "die", "Reisen",
                List.of("journey"), List.of(), null, null));
        when(aiEmbedding.embed(query)).thenReturn(embedding);
        when(vocabularySearchRepository.findSimilar(embedding, 2, 3L, 19L, 4, 8)).thenReturn(expected);

        List<Vocabulary> actual = retrieval.searchVocabulary(query, 2, 3L, 19L, 4, 8);

        assertEquals(expected, actual);
        verify(aiEmbedding).embed(query);
        verify(vocabularySearchRepository).findSimilar(embedding, 2, 3L, 19L, 4, 8);
        verifyNoInteractions(grammarSearchRepository);
    }

    @Test
    void givenGrammarQueryAndFilters_whenSearchGrammar_thenEmbedsAndReturnsMatchingKnowledge() {
        String query = "how to talk about past events";
        float[] embedding = {0.2f, 0.8f};
        List<Grammar> expected = List.of(new Grammar(
                11L, 1, 23L, "Perfekt", "perfekt", "Past tense", null, null));
        when(aiEmbedding.embed(query)).thenReturn(embedding);
        when(grammarSearchRepository.findSimilar(embedding, 1, 23L, 2, 6)).thenReturn(expected);

        List<Grammar> actual = retrieval.searchGrammar(query, 1, 23L, 2, 6);

        assertEquals(expected, actual);
        verify(aiEmbedding).embed(query);
        verify(grammarSearchRepository).findSimilar(embedding, 1, 23L, 2, 6);
        verifyNoInteractions(vocabularySearchRepository);
    }

    @Test
    void givenBlankQuery_whenSearchVocabulary_thenRejectsBeforeEmbedding() {
        assertThrows(IllegalArgumentException.class,
                () -> retrieval.searchVocabulary("  ", 1, null, null, null, 5));

        verifyNoInteractions(aiEmbedding, vocabularySearchRepository, grammarSearchRepository,
                documentChunkSearchRepository);
    }

    @Test
    void givenDocumentQueryAndScopeFilters_whenSearchDocumentChunks_thenEmbedsAndReturnsMatchingChunks() {
        String query = "a description of the past tense";
        float[] embedding = {0.4f, 0.6f};
        List<Integer> lessons = List.of(2, 3);
        List<DocumentChunk> expected = List.of(new DocumentChunk(
                31L, 19L, "Textbook passage", new float[0], "test", 4, 12, lessons, null));
        when(aiEmbedding.embed(query)).thenReturn(embedding);
        when(documentChunkSearchRepository.findSimilar(embedding, 7L, 19L, 12, lessons, 5)).thenReturn(expected);

        List<DocumentChunk> actual = retrieval.searchDocumentChunks(query, 7L, 19L, 12, lessons, 5);

        assertEquals(expected, actual);
        verify(aiEmbedding).embed(query);
        verify(documentChunkSearchRepository).findSimilar(embedding, 7L, 19L, 12, lessons, 5);
        verifyNoInteractions(vocabularySearchRepository, grammarSearchRepository);
    }

    @Test
    void givenInvalidDocumentSearchFilters_whenSearching_thenRejectsBeforeEmbedding() {
        assertThrows(IllegalArgumentException.class,
                () -> retrieval.searchDocumentChunks("tense", 0L, null, null, null, 5));
        assertThrows(IllegalArgumentException.class,
                () -> retrieval.searchDocumentChunks("tense", null, null, 0, null, 5));
        assertThrows(IllegalArgumentException.class,
                () -> retrieval.searchDocumentChunks("tense", null, null, null, List.of(0), 5));
        assertThrows(IllegalArgumentException.class,
                () -> retrieval.searchDocumentChunks("tense", null, null, null, null, 0));

        verifyNoInteractions(aiEmbedding, documentChunkSearchRepository);
    }

    @Test
    void givenNoMatchingChunks_whenSearchingDocumentContent_thenReturnsEmptyResults() {
        float[] embedding = {0.2f};
        when(aiEmbedding.embed("travel chapter")).thenReturn(embedding);
        when(documentChunkSearchRepository.findSimilar(embedding, null, null, null, null, 5))
                .thenReturn(List.of());

        assertEquals(List.of(), retrieval.searchDocumentChunks("travel chapter", null, null, null, null, 5));
    }

    @Test
    void givenDocumentChunkSearchFailure_whenSearching_thenPropagatesFailure() {
        RuntimeException failure = new RuntimeException("vector search unavailable");
        float[] embedding = {0.2f};
        when(aiEmbedding.embed("tense")).thenReturn(embedding);
        when(documentChunkSearchRepository.findSimilar(embedding, null, null, null, null, 5))
                .thenThrow(failure);

        RuntimeException actual = assertThrows(RuntimeException.class,
                () -> retrieval.searchDocumentChunks("tense", null, null, null, null, 5));

        DocumentContentRetrievalException retrievalException =
                assertInstanceOf(DocumentContentRetrievalException.class, actual);
        assertSame(failure, retrievalException.getCause());
    }
}
