package com.fkhr.languagemate.knowledge;

import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.knowledge.repository.VocabularyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
    private VocabularyManagement management;

    @BeforeEach
    void setUp() {
        repository = mock(VocabularyRepository.class);
        management = new VocabularyManagement(repository);
    }

    @Test
    void givenValidVocabulary_whenCreate_thenSavesNormalizedWordAndEmptyExamples() {
        Vocabulary input = vocabulary(null, "  Guten   Tag ", List.of("good day"), null, null);
        when(repository.findByLanguageIdAndNormalizedWordAndWordTypeId(1, "guten tag", 2L))
                .thenReturn(Optional.empty());
        when(repository.save(any(Vocabulary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Vocabulary saved = management.create(input);

        assertEquals("  Guten   Tag ", saved.word());
        assertEquals("guten tag", saved.normalizedWord());
        assertEquals(List.of("good day"), saved.translations());
        assertEquals(List.of(), saved.examples());
        verify(repository).save(saved);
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
    }

    @Test
    void givenExistingVocabulary_whenUpdate_thenPreservesCreationTimeAndSavesNormalizedWord() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        Vocabulary existing = new Vocabulary(10L, 1, 2L, null, "Wort", "wort", null, null,
                List.of("word"), List.of(), createdAt, createdAt);
        Vocabulary update = vocabulary(10L, "  Neue   Form ", List.of("new form"), List.of("Example"), null);
        when(repository.findById(10L)).thenReturn(Optional.of(existing));
        when(repository.findByLanguageIdAndNormalizedWordAndWordTypeId(1, "neue form", 2L))
                .thenReturn(Optional.empty());
        when(repository.save(any(Vocabulary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Vocabulary saved = management.update(update);

        assertEquals(createdAt, saved.createdAt());
        assertEquals("neue form", saved.normalizedWord());
        assertEquals(List.of("Example"), saved.examples());
        verify(repository).save(saved);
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
}
