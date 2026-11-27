package com.fkhr.languagemate.infrastructure.persistence.document.adapter;

import com.fkhr.languagemate.document.management.model.DocumentAnalysis;
import com.fkhr.languagemate.infrastructure.persistence.document.repository.JpaDocumentAnalysisRepository;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentAnalysisEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentEntity;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DocumentAnalysisRepositoryAdapterTest {

    @Test
    void mapsAnalysisAndDocumentReference() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        DocumentEntity document = new DocumentEntity(9L, "drive", "Book", "text/plain", null, null, null);
        DocumentAnalysisEntity entity = new DocumentAnalysisEntity(
                3L, document, 2, 4, List.of(1, 2), false, createdAt);
        JpaDocumentAnalysisRepository repository = mock(JpaDocumentAnalysisRepository.class);
        when(repository.findById(3L)).thenReturn(Optional.of(entity));

        DocumentAnalysis actual = new DocumentAnalysisRepositoryAdapter(repository, mock(EntityManager.class))
                .findById(3L).orElseThrow();

        assertEquals(new DocumentAnalysis(3L, 9L, 2, 4, List.of(1, 2), false, createdAt), actual);
    }
}
