package com.fkhr.languagemate.infrastructure.persistence.knowledge.adapter;

import com.fkhr.languagemate.infrastructure.persistence.entity.VocabularyEmbeddingEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.VocabularyEntity;
import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaVocabularyEmbeddingRepository;
import com.fkhr.languagemate.knowledge.model.VocabularyEmbedding;
import com.fkhr.languagemate.knowledge.repository.VocabularyEmbeddingRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class VocabularyEmbeddingRepositoryAdapter implements VocabularyEmbeddingRepository {

    private final JpaVocabularyEmbeddingRepository embeddingRepository;
    private final EntityManager entityManager;

    public VocabularyEmbeddingRepositoryAdapter(
            JpaVocabularyEmbeddingRepository embeddingRepository,
            EntityManager entityManager) {
        this.embeddingRepository = embeddingRepository;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<VocabularyEmbedding> findByVocabularyId(long vocabularyId) {
        return embeddingRepository.findById(vocabularyId).map(this::toModel);
    }

    @Override
    @Transactional
    public VocabularyEmbedding save(VocabularyEmbedding embedding) {
        VocabularyEmbeddingEntity existing = entityManager.find(
                VocabularyEmbeddingEntity.class, embedding.vocabularyId());
        if (existing != null) {
            existing.updateEmbedding(embedding.embedding(), embedding.embeddingModel());
            entityManager.flush();
            return toModel(existing);
        }

        VocabularyEntity vocabulary = entityManager.getReference(VocabularyEntity.class, embedding.vocabularyId());
        VocabularyEmbeddingEntity entity = new VocabularyEmbeddingEntity(
                null, vocabulary, embedding.embedding(), embedding.embeddingModel(), null);
        entityManager.persist(entity);
        entityManager.flush();
        return toModel(entity);
    }

    @Override
    @Transactional
    public void deleteByVocabularyId(long vocabularyId) {
        embeddingRepository.deleteById(vocabularyId);
    }

    private VocabularyEmbedding toModel(VocabularyEmbeddingEntity entity) {
        return new VocabularyEmbedding(
                entity.getVocabularyId(), entity.getEmbedding(), entity.getEmbeddingModel(), entity.getCreatedAt());
    }
}
