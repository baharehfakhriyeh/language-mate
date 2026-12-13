package com.fkhr.languagemate.knowledge;

import com.fkhr.languagemate.integration.ai.AiEmbedding;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.knowledge.model.VocabularyEmbedding;
import com.fkhr.languagemate.knowledge.repository.VocabularyEmbeddingRepository;
import com.fkhr.languagemate.knowledge.repository.VocabularyRepository;
import com.fkhr.languagemate.knowledge.repository.WordTypeRepository;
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

class VocabularyManagementTest {

    private VocabularyRepository repository;
    private VocabularyEmbeddingRepository embeddingRepository;
    private WordTypeRepository wordTypeRepository;
    private AiEmbedding aiEmbedding;
    private VocabularyManagement management;

    @BeforeEach
    void setUp() {
        repository = mock(VocabularyRepository.class);
        embeddingRepository = mock(VocabularyEmbeddingRepository.class);
        wordTypeRepository = mock(WordTypeRepository.class);
        aiEmbedding = mock(AiEmbedding.class);
        management = new VocabularyManagement(repository, embeddingRepository, wordTypeRepository, aiEmbedding);
        when(aiEmbedding.embed(any())).thenReturn(new float[]{0.25f, 0.75f});
        when(aiEmbedding.modelName()).thenReturn("gemini-embedding-001");
    }

    @Test
    void givenValidVocabulary_whenCreate_thenSavesNormalizedWordAndEmbedding() {
        Vocabulary input = vocabulary(null, "  Guten   Tag ", List.of("good day"), List.of("example"), null);
        when(repository.findByLanguageIdAndNormalizedWordAndWordTypeId(1, "guten tag", 2L))
                .thenReturn(Optional.empty());
        when(repository.save(any(Vocabulary.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 11L));

        Vocabulary saved = management.create(input);

        assertEquals("  Guten   Tag ", saved.word());
        assertEquals("guten tag", saved.normalizedWord());
        assertEquals(List.of("good day"), saved.translations());
        assertEquals(List.of("example"), saved.examples());
        verify(repository).save(any(Vocabulary.class));
        verify(aiEmbedding).embed("Word:   Guten   Tag \nTranslations: good day");
        ArgumentCaptor<VocabularyEmbedding> embedding = ArgumentCaptor.forClass(VocabularyEmbedding.class);
        verify(embeddingRepository).save(embedding.capture());
        assertEquals(11L, embedding.getValue().vocabularyId());
        assertEquals("gemini-embedding-001", embedding.getValue().embeddingModel());
        assertEquals(0.25f, embedding.getValue().embedding()[0]);
    }

    @Test
    void givenPreparedVocabulary_whenCreating_thenPersistsPreparedEmbeddingWithoutCallingProvider() {
        Vocabulary input = vocabulary(null, "  Guten   Tag ", List.of("good day"), List.of("example"), null);
        when(repository.findByLanguageIdAndNormalizedWordAndWordTypeId(1, "guten tag", 2L))
                .thenReturn(Optional.empty());
        when(repository.save(any(Vocabulary.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 13L));

        Vocabulary saved = management.createWithPreparedEmbedding(
                input, new float[]{0.25f, 0.75f}, "prepared-model");

        assertEquals("guten tag", saved.normalizedWord());
        ArgumentCaptor<VocabularyEmbedding> embedding = ArgumentCaptor.forClass(VocabularyEmbedding.class);
        verify(embeddingRepository).save(embedding.capture());
        assertEquals(13L, embedding.getValue().vocabularyId());
        assertEquals("prepared-model", embedding.getValue().embeddingModel());
        assertEquals(0.75f, embedding.getValue().embedding()[1]);
        verify(aiEmbedding, never()).embed(any());
    }

    @Test
    void givenExistingPreparedVocabulary_whenCreatingIfAbsent_thenSkipsWithoutSavingEmbedding() {
        Vocabulary input = vocabulary(null, "  Guten   Tag ", List.of("good day"), List.of(), null);
        when(repository.findByLanguageIdAndNormalizedWordAndWordTypeId(1, "guten tag", 2L))
                .thenReturn(Optional.of(vocabulary(11L, "Guten Tag", List.of("good day"), List.of(), null)));

        Optional<Vocabulary> saved = management.createWithPreparedEmbeddingIfAbsent(
                input, new float[]{0.25f, 0.75f}, "prepared-model");

        assertEquals(Optional.empty(), saved);
        verify(repository, never()).save(any());
        verify(embeddingRepository, never()).save(any());
        verify(aiEmbedding, never()).embed(any());
    }

    @Test
    void givenWordTypeName_whenResolving_thenUsesNormalizedReferenceName() {
        when(wordTypeRepository.findIdByName("NOUN")).thenReturn(Optional.of(7L));

        long wordTypeId = management.resolveWordTypeId(" noun ");

        assertEquals(7L, wordTypeId);
        verify(wordTypeRepository).findIdByName("NOUN");
    }

    @Test
    void givenNaturalLanguagePluralType_whenResolving_thenUsesCanonicalReferenceName() {
        when(wordTypeRepository.findIdByName("VERB")).thenReturn(Optional.of(4L));

        long wordTypeId = management.resolveWordTypeId("German verbs");

        assertEquals(4L, wordTypeId);
        verify(wordTypeRepository).findIdByName("VERB");
    }

    @Test
    void givenOptionalEmbeddingFields_whenCreate_thenIncludesOnlyAvailableValues() {
        Vocabulary input = new Vocabulary(null, 1, 2L, null, "Wort", null, "das", "Wörter",
                List.of("word", "mot"), List.of(), null, null);
        when(repository.findByLanguageIdAndNormalizedWordAndWordTypeId(1, "wort", 2L))
                .thenReturn(Optional.empty());
        when(repository.save(any(Vocabulary.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 12L));

        management.create(input);

        verify(aiEmbedding).embed("Word: Wort\nTranslations: word; mot\nArticle: das\nPlural form: Wörter");
    }

    @Test
    void givenVocabularyWithoutWordType_whenCreate_thenRejectsWithoutSaving() {
        Vocabulary input = new Vocabulary(null, 1, 0, null, "Wort", null,
                null, null, List.of("word"), List.of(), null, null);

        assertThrows(IllegalArgumentException.class, () -> management.create(input));

        verify(repository, never()).save(any());
    }

    @Test
    void givenVocabularyWithoutNonEmptyTranslation_whenCreate_thenRejectsWithoutSaving() {
        Vocabulary input = vocabulary(null, "Wort", List.of(" ", "\t"), List.of(), null);

        assertThrows(IllegalArgumentException.class, () -> management.create(input));

        verify(repository, never()).save(any());
    }

    @Test
    void givenDuplicateVocabulary_whenCreate_thenRejectsWithoutSaving() {
        Vocabulary input = vocabulary(null, "Wort", List.of("word"), List.of(), null);
        when(repository.findByLanguageIdAndNormalizedWordAndWordTypeId(1, "wort", 2L))
                .thenReturn(Optional.of(vocabulary(10L, "wort", List.of("word"), List.of(), null)));

        assertThrows(IllegalArgumentException.class, () -> management.create(input));

        verify(repository, never()).save(any());
        verify(aiEmbedding, never()).embed(any());
    }

    @Test
    void givenExistingVocabulary_whenUpdateAndEmbeddingInputChanges_thenRegeneratesEmbedding() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        Vocabulary existing = vocabulary(10L, "Wort", List.of("word"), List.of(), createdAt);
        Vocabulary update = vocabulary(10L, "  Neue   Form ", List.of("new form"), List.of(), null);
        when(repository.findById(10L)).thenReturn(Optional.of(existing));
        when(repository.findByLanguageIdAndNormalizedWordAndWordTypeId(1, "neue form", 2L))
                .thenReturn(Optional.empty());
        when(embeddingRepository.findByVocabularyId(10L)).thenReturn(Optional.of(
                new VocabularyEmbedding(10L, new float[]{0.1f}, "gemini-embedding-001", createdAt)));
        when(repository.save(any(Vocabulary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Vocabulary saved = management.update(update);

        assertEquals(createdAt, saved.createdAt());
        assertEquals("neue form", saved.normalizedWord());
        verify(aiEmbedding).embed("Word:   Neue   Form \nTranslations: new form");
        verify(embeddingRepository).save(any(VocabularyEmbedding.class));
    }

    @Test
    void givenOnlyNonEmbeddingFieldsChanged_whenUpdate_thenDoesNotRegenerateEmbedding() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        Vocabulary existing = new Vocabulary(10L, 1, 2L, 3L, "Wort", "wort", "das", "Wörter",
                List.of("word"), List.of("old example"), createdAt, createdAt);
        Vocabulary update = new Vocabulary(10L, 1, 2L, 4L, "Wort", "wort", "das", "Wörter",
                List.of("word"), List.of("new example"), createdAt, createdAt);
        when(repository.findById(10L)).thenReturn(Optional.of(existing));
        when(repository.findByLanguageIdAndNormalizedWordAndWordTypeId(1, "wort", 2L))
                .thenReturn(Optional.of(existing));
        when(embeddingRepository.findByVocabularyId(10L)).thenReturn(Optional.of(
                new VocabularyEmbedding(10L, new float[]{0.1f}, "gemini-embedding-001", createdAt)));
        when(repository.save(any(Vocabulary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        management.update(update);

        verify(aiEmbedding, never()).embed(any());
        verify(embeddingRepository, never()).save(any(VocabularyEmbedding.class));
    }

    @Test
    void givenEmbeddingGenerationFails_whenCreate_thenDoesNotSaveVocabulary() {
        Vocabulary input = vocabulary(null, "Wort", List.of("word"), List.of(), null);
        when(repository.findByLanguageIdAndNormalizedWordAndWordTypeId(1, "wort", 2L))
                .thenReturn(Optional.empty());
        when(aiEmbedding.embed(any())).thenThrow(new RuntimeException("embedding failed"));

        assertThrows(RuntimeException.class, () -> management.create(input));

        verify(repository, never()).save(any(Vocabulary.class));
    }

    @Test
    void givenVocabularyFilters_whenFindByFilters_thenDelegatesAllFilters() {
        List<Vocabulary> expected = List.of(vocabulary(10L, "Wort", List.of("word"), List.of(), null));
        when(repository.findByFilters(1, 2L, 3L, 4)).thenReturn(expected);

        List<Vocabulary> actual = management.findByFilters(1, 2L, 3L, 4);

        assertEquals(expected, actual);
        verify(repository).findByFilters(1, 2L, 3L, 4);
    }

    @Test
    void givenVocabularyId_whenDelete_thenDelegatesDeletion() {
        management.delete(10L);

        verify(repository).deleteById(10L);
    }

    private Vocabulary vocabulary(Long id, String word, List<String> translations, List<String> examples,
                                  Instant createdAt) {
        return new Vocabulary(id, 1, 2L, null, word, null, null, null, translations, examples,
                createdAt, createdAt);
    }

    private Vocabulary withId(Vocabulary vocabulary, long id) {
        return new Vocabulary(id, vocabulary.languageId(), vocabulary.wordTypeId(), vocabulary.analysisId(),
                vocabulary.word(), vocabulary.normalizedWord(), vocabulary.article(), vocabulary.pluralForm(),
                vocabulary.translations(), vocabulary.examples(), vocabulary.createdAt(), vocabulary.updatedAt());
    }
}
