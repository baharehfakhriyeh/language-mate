package com.fkhr.languagemate.document.management;

import com.fkhr.languagemate.document.management.model.Document;
import com.fkhr.languagemate.document.management.model.DocumentAnalysis;
import com.fkhr.languagemate.document.management.repository.DocumentAnalysisRepository;
import com.fkhr.languagemate.document.management.repository.DocumentChunkRepository;
import com.fkhr.languagemate.document.management.repository.DocumentRepository;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentManagementTest {

    @Test
    void givenExistingDriveDocument_whenFindingOrCreating_thenReusesExistingRecord() {
        DocumentRepository documents = mock(DocumentRepository.class);
        Document existing = new Document(14L, "drive-14", "Saved name", "text/plain", null, 10L, null);
        when(documents.findByDriveFileId("drive-14")).thenReturn(Optional.of(existing));
        DocumentManagement management = new DocumentManagement(
                documents, mock(DocumentAnalysisRepository.class), mock(DocumentChunkRepository.class));

        Document result = management.findOrCreate(
                new DriveFileMetadata("drive-14", "New name", "text/plain", null, 20L));

        assertEquals(existing, result);
        verify(documents, never()).save(any());
    }

    @Test
    void givenNewDriveDocument_whenFindingOrCreating_thenPersistsAvailableMetadata() {
        DocumentRepository documents = mock(DocumentRepository.class);
        DriveFileMetadata metadata = new DriveFileMetadata("drive-new", "New file", "text/plain", "link", 20L);
        when(documents.findByDriveFileId("drive-new")).thenReturn(Optional.empty());
        when(documents.save(any())).thenAnswer(invocation -> {
            Document unsaved = invocation.getArgument(0);
            return new Document(21L, unsaved.driveFileId(), unsaved.name(), unsaved.mimeType(),
                    unsaved.webViewLink(), unsaved.fileSize(), null);
        });
        DocumentManagement management = new DocumentManagement(
                documents, mock(DocumentAnalysisRepository.class), mock(DocumentChunkRepository.class));

        Document saved = management.findOrCreate(metadata);

        assertEquals(21L, saved.id());
        assertEquals(metadata.driveFileId(), saved.driveFileId());
        assertEquals(metadata.name(), saved.name());
    }

    @Test
    void givenBlankDriveFileId_whenFindingOrCreating_thenRejectsBeforePersistence() {
        DocumentRepository documents = mock(DocumentRepository.class);
        DocumentManagement management = new DocumentManagement(
                documents, mock(DocumentAnalysisRepository.class), mock(DocumentChunkRepository.class));

        assertThrows(IllegalArgumentException.class,
                () -> management.findOrCreate(new DriveFileMetadata(" ", "Name", "text/plain", null, null)));

        verify(documents, never()).save(any());
    }

    @Test
    void givenMatchingSavedScope_whenCheckingDuplicate_thenReturnsTrue() {
        DocumentRepository documents = mock(DocumentRepository.class);
        DocumentAnalysisRepository analyses = mock(DocumentAnalysisRepository.class);
        when(documents.findByDriveFileId("drive-14"))
                .thenReturn(Optional.of(new Document(14L, "drive-14", "Book", "application/pdf", null, null, null)));
        when(analyses.findByDocumentId(14L)).thenReturn(List.of(
                new DocumentAnalysis(4L, 14L, 2, 4, List.of(), false, null)));
        DocumentManagement management = new DocumentManagement(
                documents, analyses, mock(DocumentChunkRepository.class));

        boolean duplicate = management.hasAnalysisForScope("drive-14", DocumentScopeRequest.pageRange(2, 4));

        assertEquals(true, duplicate);
    }

    @Test
    void givenDifferentLessonScope_whenCheckingDuplicate_thenReturnsFalse() {
        DocumentRepository documents = mock(DocumentRepository.class);
        DocumentAnalysisRepository analyses = mock(DocumentAnalysisRepository.class);
        when(documents.findByDriveFileId("drive-14"))
                .thenReturn(Optional.of(new Document(14L, "drive-14", "Book", "application/pdf", null, null, null)));
        when(analyses.findByDocumentId(14L)).thenReturn(List.of(
                new DocumentAnalysis(4L, 14L, null, null, List.of(2, 3), false, null)));
        DocumentManagement management = new DocumentManagement(
                documents, analyses, mock(DocumentChunkRepository.class));

        boolean duplicate = management.hasAnalysisForScope(
                "drive-14", DocumentScopeRequest.lessons(Set.of(2, 4)));

        assertEquals(false, duplicate);
    }
}
