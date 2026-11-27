package com.fkhr.languagemate.infrastructure.persistence.document.adapter;

import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.document.management.repository.DocumentChunkRepository;
import com.fkhr.languagemate.infrastructure.persistence.document.repository.JpaDocumentChunkRepository;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentAnalysisEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentChunkEntity;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Repository
@Transactional(readOnly = true)
public class DocumentChunkRepositoryAdapter implements DocumentChunkRepository {

    private final JpaDocumentChunkRepository chunkRepository;
    private final EntityManager entityManager;

    public DocumentChunkRepositoryAdapter(JpaDocumentChunkRepository chunkRepository, EntityManager entityManager) {
        this.chunkRepository = chunkRepository;
        this.entityManager = entityManager;
    }

    @Override
    public List<DocumentChunk> findByAnalysisId(long analysisId) {
        return chunkRepository.findAllByAnalysis_IdOrderByChunkIndexAsc(analysisId)
                .stream().map(this::toModel).toList();
    }

    @Override
    @Transactional
    public List<DocumentChunk> saveAll(Collection<DocumentChunk> chunks) {
        List<DocumentChunkEntity> entities = chunks.stream().map(this::toEntity).toList();
        return chunkRepository.saveAll(entities).stream().map(this::toModel).toList();
    }

    private DocumentChunkEntity toEntity(DocumentChunk chunk) {
        return new DocumentChunkEntity(
                chunk.id(),
                entityManager.getReference(DocumentAnalysisEntity.class, chunk.analysisId()),
                chunk.content(),
                chunk.embedding(),
                chunk.embeddingModel(),
                chunk.chunkIndex(),
                chunk.pageNumber(),
                chunk.lessonNumbers(),
                chunk.createdAt());
    }

    private DocumentChunk toModel(DocumentChunkEntity entity) {
        return new DocumentChunk(
                entity.getId(),
                entity.getAnalysis().getId(),
                entity.getContent(),
                entity.getEmbedding(),
                entity.getEmbeddingModel(),
                entity.getChunkIndex(),
                entity.getPageNumber(),
                entity.getLessonNumbers(),
                entity.getCreatedAt());
    }
}
