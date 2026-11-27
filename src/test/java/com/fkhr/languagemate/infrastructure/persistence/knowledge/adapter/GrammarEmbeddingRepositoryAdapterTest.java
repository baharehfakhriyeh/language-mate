package com.fkhr.languagemate.infrastructure.persistence.knowledge.adapter;

import com.fkhr.languagemate.infrastructure.persistence.entity.GrammarEmbeddingEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.GrammarEntity;
import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaGrammarEmbeddingRepository;
import com.fkhr.languagemate.knowledge.model.GrammarEmbedding;
import org.junit.jupiter.api.Test;
import jakarta.persistence.EntityManager;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GrammarEmbeddingRepositoryAdapterTest {

    @Test
    void mapsEmbeddingRowToOwnedModel() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        float[] vector = {0.75f, 0.5f};
        GrammarEntity grammar = new GrammarEntity(8L, null, null, null, null, null, null, null);
        GrammarEmbeddingEntity entity = new GrammarEmbeddingEntity(8L, grammar, vector, "test-model", createdAt);
        JpaGrammarEmbeddingRepository repository = mock(JpaGrammarEmbeddingRepository.class);
        when(repository.findById(8L)).thenReturn(Optional.of(entity));

        GrammarEmbedding actual = new GrammarEmbeddingRepositoryAdapter(repository, mock(EntityManager.class))
                .findByGrammarId(8L).orElseThrow();

        assertEquals(8L, actual.grammarId());
        assertEquals("test-model", actual.embeddingModel());
        assertEquals(createdAt, actual.createdAt());
        assertArrayEquals(vector, actual.embedding());
    }
}
