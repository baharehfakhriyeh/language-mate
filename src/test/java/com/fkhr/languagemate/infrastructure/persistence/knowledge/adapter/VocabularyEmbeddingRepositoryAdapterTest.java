package com.fkhr.languagemate.infrastructure.persistence.knowledge.adapter;

import com.fkhr.languagemate.infrastructure.persistence.entity.VocabularyEmbeddingEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.VocabularyEntity;
import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaVocabularyEmbeddingRepository;
import com.fkhr.languagemate.knowledge.model.VocabularyEmbedding;
import org.junit.jupiter.api.Test;
import jakarta.persistence.EntityManager;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VocabularyEmbeddingRepositoryAdapterTest {

    @Test
    void mapsEmbeddingRowToOwnedModel() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        float[] vector = {0.25f, -0.5f};
        VocabularyEntity vocabulary = new VocabularyEntity(
                7L, null, null, null, null, null, null, null, null, null, null, null);
        VocabularyEmbeddingEntity entity = new VocabularyEmbeddingEntity(
                7L, vocabulary, vector, "test-model", createdAt);
        JpaVocabularyEmbeddingRepository repository = mock(JpaVocabularyEmbeddingRepository.class);
        when(repository.findById(7L)).thenReturn(Optional.of(entity));

        VocabularyEmbedding actual = new VocabularyEmbeddingRepositoryAdapter(repository, mock(EntityManager.class))
                .findByVocabularyId(7L).orElseThrow();

        assertEquals(7L, actual.vocabularyId());
        assertEquals("test-model", actual.embeddingModel());
        assertEquals(createdAt, actual.createdAt());
        assertArrayEquals(vector, actual.embedding());
    }
}
