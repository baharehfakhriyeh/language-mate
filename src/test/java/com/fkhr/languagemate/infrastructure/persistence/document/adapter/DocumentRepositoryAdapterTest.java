package com.fkhr.languagemate.infrastructure.persistence.document.adapter;

import com.fkhr.languagemate.document.management.model.Document;
import com.fkhr.languagemate.infrastructure.persistence.document.repository.JpaDocumentRepository;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentEntity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DocumentRepositoryAdapterTest {

    @Test
    void mapsDocumentMetadata() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        DocumentEntity entity = new DocumentEntity(2L, "drive-file", "Book", "application/pdf",
                "https://example.test", 100L, createdAt);
        JpaDocumentRepository repository = mock(JpaDocumentRepository.class);
        when(repository.findById(2L)).thenReturn(Optional.of(entity));

        Document actual = new DocumentRepositoryAdapter(repository).findById(2L).orElseThrow();

        assertEquals(new Document(2L, "drive-file", "Book", "application/pdf",
                "https://example.test", 100L, createdAt), actual);
    }
}
