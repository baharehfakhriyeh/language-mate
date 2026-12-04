package com.fkhr.languagemate.document.management;

import com.fkhr.languagemate.document.management.model.Document;
import com.fkhr.languagemate.document.management.model.DocumentAnalysis;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import com.fkhr.languagemate.document.management.repository.DocumentAnalysisRepository;
import com.fkhr.languagemate.document.management.repository.DocumentChunkRepository;
import com.fkhr.languagemate.document.management.repository.DocumentRepository;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/** Coordinates document records through Document Management's repository contracts. */
@Service
public class DocumentManagement {

    private final DocumentRepository documentRepository;
    private final DocumentAnalysisRepository analysisRepository;
    private final DocumentChunkRepository chunkRepository;

    public DocumentManagement(
            DocumentRepository documentRepository,
            DocumentAnalysisRepository analysisRepository,
            DocumentChunkRepository chunkRepository) {
        this.documentRepository = Objects.requireNonNull(documentRepository);
        this.analysisRepository = Objects.requireNonNull(analysisRepository);
        this.chunkRepository = Objects.requireNonNull(chunkRepository);
    }

    public Document findOrCreate(DriveFileMetadata metadata) {
        Objects.requireNonNull(metadata, "Drive file metadata must not be null");
        if (metadata.driveFileId() == null || metadata.driveFileId().isBlank()) {
            throw new IllegalArgumentException("Drive file ID must not be blank");
        }
        return documentRepository.findByDriveFileId(metadata.driveFileId())
                .orElseGet(() -> documentRepository.save(new Document(
                        null,
                        metadata.driveFileId(),
                        metadata.name(),
                        metadata.mimeType(),
                        metadata.webViewLink(),
                        metadata.fileSize(),
                        null)));
    }

    public DocumentAnalysis saveAnalysis(DocumentAnalysis analysis) {
        return analysisRepository.save(Objects.requireNonNull(analysis));
    }

    public boolean hasAnalysisForScope(String driveFileId, DocumentScopeRequest scope) {
        Objects.requireNonNull(scope, "Document scope must not be null");
        return documentRepository.findByDriveFileId(Objects.requireNonNull(driveFileId))
                .map(document -> analysisRepository.findByDocumentId(document.id()).stream()
                        .anyMatch(analysis -> matchesScope(analysis, scope)))
                .orElse(false);
    }

    private boolean matchesScope(DocumentAnalysis analysis, DocumentScopeRequest scope) {
        return switch (scope.type()) {
            case WHOLE_DOCUMENT -> analysis.wholeDocument();
            case PAGE_RANGE -> !analysis.wholeDocument()
                    && Objects.equals(analysis.pageStart(), scope.pageStart())
                    && Objects.equals(analysis.pageEnd(), scope.pageEnd());
            case LESSONS -> !analysis.wholeDocument()
                    && analysis.pageStart() == null
                    && analysis.pageEnd() == null
                    && analysis.lessonNumbers() != null
                    && analysis.lessonNumbers().stream().sorted().toList()
                    .equals(scope.lessonNumbers().stream().sorted().toList());
        };
    }

    public List<DocumentChunk> saveChunks(Collection<DocumentChunk> chunks) {
        Objects.requireNonNull(chunks, "Document chunks must not be null");
        if (chunks.isEmpty()) {
            return List.of();
        }
        return chunkRepository.saveAll(chunks);
    }
}
