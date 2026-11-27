package com.fkhr.languagemate.infrastructure.persistence.document.adapter;

import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.infrastructure.persistence.document.repository.JpaDocumentChunkRepository;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentAnalysisEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentChunkEntity;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DocumentChunkRepositoryAdapterTest {

    @Test
    void mapsChunkFieldsAndAnalysisReference() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        float[] vector = {0.25f, -0.5f};
        DocumentAnalysisEntity analysis = new DocumentAnalysisEntity(6L, null, null, null, null, true, null);
        DocumentChunkEntity entity = new DocumentChunkEntity(
                7L, analysis, "content", vector, "test-model", 2, 4, List.of(3), createdAt);
        JpaDocumentChunkRepository repository = mock(JpaDocumentChunkRepository.class);
        when(repository.findAllByAnalysis_IdOrderByChunkIndexAsc(6L)).thenReturn(List.of(entity));

        DocumentChunk actual = new DocumentChunkRepositoryAdapter(repository, mock(EntityManager.class))
                .findByAnalysisId(6L).getFirst();

        assertEquals(7L, actual.id());
        assertEquals(6L, actual.analysisId());
        assertEquals("content", actual.content());
        assertArrayEquals(vector, actual.embedding());
        assertEquals("test-model", actual.embeddingModel());
        assertEquals(2, actual.chunkIndex());
        assertEquals(4, actual.pageNumber());
        assertEquals(List.of(3), actual.lessonNumbers());
        assertEquals(createdAt, actual.createdAt());
    }
}
