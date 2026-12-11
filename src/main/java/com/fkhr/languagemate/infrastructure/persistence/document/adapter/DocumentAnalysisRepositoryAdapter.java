package com.fkhr.languagemate.infrastructure.persistence.document.adapter;

import com.fkhr.languagemate.document.management.model.DocumentAnalysis;
import com.fkhr.languagemate.document.management.repository.DocumentAnalysisRepository;
import com.fkhr.languagemate.infrastructure.persistence.document.repository.JpaDocumentAnalysisRepository;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentAnalysisEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentEntity;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class DocumentAnalysisRepositoryAdapter implements DocumentAnalysisRepository {

    private final JpaDocumentAnalysisRepository analysisRepository;
    private final EntityManager entityManager;

    public DocumentAnalysisRepositoryAdapter(
            JpaDocumentAnalysisRepository analysisRepository,
            EntityManager entityManager) {
        this.analysisRepository = analysisRepository;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<DocumentAnalysis> findById(long id) {
        return analysisRepository.findById(id).map(this::toModel);
    }

    @Override
    public List<DocumentAnalysis> findByDocumentId(long documentId) {
        return analysisRepository.findAllByDocument_IdOrderByIdAsc(documentId).stream().map(this::toModel).toList();
    }

    @Override
    @Transactional
    public DocumentAnalysis save(DocumentAnalysis analysis) {
        DocumentAnalysisEntity entity = new DocumentAnalysisEntity(
                analysis.id(),
                analysis.documentId() == null ? null
                        : entityManager.getReference(DocumentEntity.class, analysis.documentId()),
                analysis.pageStart(),
                analysis.pageEnd(),
                analysis.lessonNumbers(),
                analysis.wholeDocument(),
                analysis.createdAt());
        return toModel(analysisRepository.save(entity));
    }

    @Override
    @Transactional
    public void deleteById(long id) {
        analysisRepository.deleteById(id);
    }

    private DocumentAnalysis toModel(DocumentAnalysisEntity entity) {
        return new DocumentAnalysis(
                entity.getId(),
                entity.getDocument() == null ? null : entity.getDocument().getId(),
                entity.getPageStart(),
                entity.getPageEnd(),
                entity.getLessonNumbers(),
                entity.isWholeDocument(),
                entity.getCreatedAt());
    }
}
