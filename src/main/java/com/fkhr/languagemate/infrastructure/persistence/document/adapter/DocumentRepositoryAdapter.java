package com.fkhr.languagemate.infrastructure.persistence.document.adapter;

import com.fkhr.languagemate.document.management.model.Document;
import com.fkhr.languagemate.document.management.repository.DocumentRepository;
import com.fkhr.languagemate.infrastructure.persistence.document.repository.JpaDocumentRepository;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentEntity;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class DocumentRepositoryAdapter implements DocumentRepository {

    private final JpaDocumentRepository documentRepository;

    public DocumentRepositoryAdapter(JpaDocumentRepository documentRepository) {
        this.documentRepository = documentRepository;
    }

    @Override
    public Optional<Document> findById(long id) {
        return documentRepository.findById(id).map(this::toModel);
    }

    @Override
    public Optional<Document> findByDriveFileId(String driveFileId) {
        return documentRepository.findByDriveFileId(driveFileId).map(this::toModel);
    }

    @Override
    @Transactional
    public Document save(Document document) {
        DocumentEntity entity = new DocumentEntity(
                document.id(),
                document.driveFileId(),
                document.name(),
                document.mimeType(),
                document.webViewLink(),
                document.fileSize(),
                document.createdAt());
        return toModel(documentRepository.save(entity));
    }

    @Override
    @Transactional
    public void deleteById(long id) {
        documentRepository.deleteById(id);
    }

    private Document toModel(DocumentEntity entity) {
        return new Document(
                entity.getId(),
                entity.getDriveFileId(),
                entity.getName(),
                entity.getMimeType(),
                entity.getWebViewLink(),
                entity.getFileSize(),
                entity.getCreatedAt());
    }
}
