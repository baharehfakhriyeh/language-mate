package com.fkhr.languagemate.infrastructure.persistence.knowledge.adapter;

import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentAnalysisEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.LanguageEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.VocabularyEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.WordTypeEntity;
import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaVocabularyRepository;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import jakarta.persistence.EntityManager;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VocabularyRepositoryAdapterTest {

    @Test
    void mapsVocabularyFieldsAndRelationships() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        Instant updatedAt = Instant.parse("2026-01-02T00:00:00Z");
        LanguageEntity language = new LanguageEntity(1, "de", "German", "Deutsch");
        WordTypeEntity wordType = new WordTypeEntity(2L, "NOUN");
        DocumentAnalysisEntity analysis = new DocumentAnalysisEntity(
                3L, null, null, null, null, true, null);
        VocabularyEntity entity = new VocabularyEntity(
                4L, language, wordType, analysis, "Wort", "wort", "das", "Wörter",
                List.of("word"), List.of("Das Wort."), createdAt, updatedAt);
        JpaVocabularyRepository repository = mock(JpaVocabularyRepository.class);
        when(repository.findById(4L)).thenReturn(Optional.of(entity));

        VocabularyRepositoryAdapter adapter = new VocabularyRepositoryAdapter(
                repository, mock(NamedParameterJdbcTemplate.class), mock(EntityManager.class));

        assertEquals(new Vocabulary(4L, 1, 2L, 3L, "Wort", "wort", "das", "Wörter",
                List.of("word"), List.of("Das Wort."), createdAt, updatedAt), adapter.findById(4L).orElseThrow());
    }
}
