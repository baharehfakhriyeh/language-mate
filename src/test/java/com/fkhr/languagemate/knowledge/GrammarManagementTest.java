package com.fkhr.languagemate.knowledge;

import com.fkhr.languagemate.integration.ai.AiEmbedding;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.GrammarEmbedding;
import com.fkhr.languagemate.knowledge.repository.GrammarEmbeddingRepository;
import com.fkhr.languagemate.knowledge.repository.GrammarRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GrammarManagementTest {

    private GrammarRepository repository;
    private GrammarEmbeddingRepository embeddingRepository;
    private AiEmbedding aiEmbedding;
    private GrammarManagement management;

    @BeforeEach
    void setUp() {
        repository = mock(GrammarRepository.class);
        embeddingRepository = mock(GrammarEmbeddingRepository.class);
        aiEmbedding = mock(AiEmbedding.class);
        management = new GrammarManagement(repository, embeddingRepository, aiEmbedding);
        when(aiEmbedding.embed(any())).thenReturn(new float[]{0.4f, 0.6f});
        when(aiEmbedding.modelName()).thenReturn("gemini-embedding-001");
    }

    @Test
    void givenValidGrammar_whenCreate_thenSavesGrammarAndEmbedding() {
        Grammar input = grammar(null, "  Present   Perfect ", "A tense.", null);
        when(repository.findByLanguageIdAndNormalizedTitle(1, "present perfect"))
                .thenReturn(Optional.empty());
        when(repository.save(any(Grammar.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 11L));

        Grammar saved = management.create(input);

        assertEquals("  Present   Perfect ", saved.title());
        assertEquals("present perfect", saved.normalizedTitle());
        assertEquals("A tense.", saved.explanation());
        verify(aiEmbedding).embed("Title:   Present   Perfect \nExplanation: A tense.");
        ArgumentCaptor<GrammarEmbedding> embedding = ArgumentCaptor.forClass(GrammarEmbedding.class);
        verify(embeddingRepository).save(embedding.capture());
        assertEquals(11L, embedding.getValue().grammarId());
        assertEquals("gemini-embedding-001", embedding.getValue().embeddingModel());
        assertEquals(0.4f, embedding.getValue().embedding()[0]);
    }

    @Test
    void givenPreparedGrammar_whenCreating_thenPersistsPreparedEmbeddingWithoutCallingProvider() {
        Grammar input = grammar(null, "  Present   Perfect ", "A tense.", null);
        when(repository.findByLanguageIdAndNormalizedTitle(1, "present perfect"))
                .thenReturn(Optional.empty());
        when(repository.save(any(Grammar.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 12L));

        Grammar saved = management.createWithPreparedEmbedding(input, new float[]{0.2f, 0.8f}, "prepared-model");

        assertEquals("present perfect", saved.normalizedTitle());
        ArgumentCaptor<GrammarEmbedding> embedding = ArgumentCaptor.forClass(GrammarEmbedding.class);
        verify(embeddingRepository).save(embedding.capture());
        assertEquals(12L, embedding.getValue().grammarId());
        assertEquals("prepared-model", embedding.getValue().embeddingModel());
        assertEquals(0.8f, embedding.getValue().embedding()[1]);
        verify(aiEmbedding, never()).embed(any());
    }

    @Test
    void givenExistingPreparedGrammar_whenCreatingIfAbsent_thenSkipsWithoutSavingEmbedding() {
        Grammar input = grammar(null, "  Present   Perfect ", "A tense.", null);
        when(repository.findByLanguageIdAndNormalizedTitle(1, "present perfect"))
                .thenReturn(Optional.of(grammar(11L, "Present Perfect", "Existing tense.", null)));

        Optional<Grammar> saved = management.createWithPreparedEmbeddingIfAbsent(
                input, new float[]{0.2f, 0.8f}, "prepared-model");

        assertEquals(Optional.empty(), saved);
        verify(repository, never()).save(any());
        verify(embeddingRepository, never()).save(any());
        verify(aiEmbedding, never()).embed(any());
    }

    @Test
    void givenGrammarWithoutLanguage_whenCreate_thenRejectsWithoutSaving() {
        Grammar input = new Grammar(null, 0, null, "Rule", null, "Explanation", null, null);

        assertThrows(IllegalArgumentException.class, () -> management.create(input));

        verify(repository, never()).save(any());
        verify(aiEmbedding, never()).embed(any());
    }

    @Test
    void givenGrammarWithoutTitle_whenCreate_thenRejectsWithoutSaving() {
        Grammar input = new Grammar(null, 1, null, "  \t ", null, "Explanation", null, null);

        assertThrows(IllegalArgumentException.class, () -> management.create(input));

        verify(repository, never()).save(any());
    }

    @Test
    void givenGrammarWithoutExplanation_whenCreate_thenRejectsWithoutSaving() {
        Grammar input = grammar(null, "Rule", "   ", null);

        assertThrows(IllegalArgumentException.class, () -> management.create(input));

        verify(repository, never()).save(any());
    }

    @Test
    void givenDuplicateGrammar_whenCreate_thenRejectsWithoutSaving() {
        Grammar input = grammar(null, "Rule", "Explanation", null);
        when(repository.findByLanguageIdAndNormalizedTitle(1, "rule"))
                .thenReturn(Optional.of(grammar(4L, "Rule", "Existing", null)));

        assertThrows(IllegalArgumentException.class, () -> management.create(input));

        verify(repository, never()).save(any());
        verify(aiEmbedding, never()).embed(any());
    }

    @Test
    void givenExistingGrammar_whenUpdateAndEmbeddingInputChanges_thenRegeneratesEmbedding() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        Grammar existing = grammar(4L, "Old title", "Old explanation", createdAt);
        Grammar update = grammar(4L, "  New   Title ", "Updated explanation", null);
        when(repository.findById(4L)).thenReturn(Optional.of(existing));
        when(repository.findByLanguageIdAndNormalizedTitle(1, "new title")).thenReturn(Optional.empty());
        when(embeddingRepository.findByGrammarId(4L)).thenReturn(Optional.of(
                new GrammarEmbedding(4L, new float[]{0.1f}, "gemini-embedding-001", createdAt)));
        when(repository.save(any(Grammar.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Grammar saved = management.update(update);

        assertEquals(createdAt, saved.createdAt());
        assertEquals("new title", saved.normalizedTitle());
        assertEquals("Updated explanation", saved.explanation());
        verify(aiEmbedding).embed("Title:   New   Title \nExplanation: Updated explanation");
        verify(embeddingRepository).save(any(GrammarEmbedding.class));
    }

    @Test
    void givenOnlyNonEmbeddingFieldsChanged_whenUpdate_thenDoesNotRegenerateEmbedding() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        Grammar existing = new Grammar(4L, 1, 3L, "Rule", "rule", "Explanation", createdAt, createdAt);
        Grammar update = new Grammar(4L, 1, 5L, "Rule", "rule", "Explanation", createdAt, createdAt);
        when(repository.findById(4L)).thenReturn(Optional.of(existing));
        when(repository.findByLanguageIdAndNormalizedTitle(1, "rule")).thenReturn(Optional.of(existing));
        when(embeddingRepository.findByGrammarId(4L)).thenReturn(Optional.of(
                new GrammarEmbedding(4L, new float[]{0.1f}, "gemini-embedding-001", createdAt)));
        when(repository.save(any(Grammar.class))).thenAnswer(invocation -> invocation.getArgument(0));

        management.update(update);

        verify(aiEmbedding, never()).embed(any());
        verify(embeddingRepository, never()).save(any(GrammarEmbedding.class));
    }

    @Test
    void givenEmbeddingGenerationFails_whenCreate_thenDoesNotSaveGrammar() {
        Grammar input = grammar(null, "Rule", "Explanation", null);
        when(repository.findByLanguageIdAndNormalizedTitle(1, "rule")).thenReturn(Optional.empty());
        when(aiEmbedding.embed(any())).thenThrow(new RuntimeException("embedding failed"));

        assertThrows(RuntimeException.class, () -> management.create(input));

        verify(repository, never()).save(any(Grammar.class));
    }

    @Test
    void givenGrammarFilters_whenFindByFilters_thenDelegatesAllFilters() {
        List<Grammar> expected = List.of(grammar(4L, "Rule", "Explanation", null));
        when(repository.findByFilters(1, 2L, 3)).thenReturn(expected);

        List<Grammar> actual = management.findByFilters(1, 2L, 3);

        assertEquals(expected, actual);
        verify(repository).findByFilters(1, 2L, 3);
    }

    @Test
    void givenGrammarId_whenDelete_thenDelegatesDeletion() {
        management.delete(4L);

        verify(repository).deleteById(4L);
    }

    private Grammar grammar(Long id, String title, String explanation, Instant createdAt) {
        return new Grammar(id, 1, null, title, null, explanation, createdAt, createdAt);
    }

    private Grammar withId(Grammar grammar, long id) {
        return new Grammar(id, grammar.languageId(), grammar.analysisId(), grammar.title(),
                grammar.normalizedTitle(), grammar.explanation(), grammar.createdAt(), grammar.updatedAt());
    }
}
