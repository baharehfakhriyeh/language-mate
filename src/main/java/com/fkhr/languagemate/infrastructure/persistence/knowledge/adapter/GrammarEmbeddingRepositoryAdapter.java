package com.fkhr.languagemate.infrastructure.persistence.knowledge.adapter;

import com.fkhr.languagemate.infrastructure.persistence.entity.GrammarEmbeddingEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.GrammarEntity;
import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaGrammarEmbeddingRepository;
import com.fkhr.languagemate.knowledge.model.GrammarEmbedding;
import com.fkhr.languagemate.knowledge.repository.GrammarEmbeddingRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class GrammarEmbeddingRepositoryAdapter implements GrammarEmbeddingRepository {

    private final JpaGrammarEmbeddingRepository embeddingRepository;
    private final EntityManager entityManager;

    public GrammarEmbeddingRepositoryAdapter(
            JpaGrammarEmbeddingRepository embeddingRepository,
            EntityManager entityManager) {
        this.embeddingRepository = embeddingRepository;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<GrammarEmbedding> findByGrammarId(long grammarId) {
        return embeddingRepository.findById(grammarId).map(this::toModel);
    }

    @Override
    @Transactional
    public GrammarEmbedding save(GrammarEmbedding embedding) {
        GrammarEmbeddingEntity existing = entityManager.find(GrammarEmbeddingEntity.class, embedding.grammarId());
        if (existing != null) {
            existing.updateEmbedding(embedding.embedding(), embedding.embeddingModel());
            entityManager.flush();
            return toModel(existing);
        }

        GrammarEntity grammar = entityManager.getReference(GrammarEntity.class, embedding.grammarId());
        GrammarEmbeddingEntity entity = new GrammarEmbeddingEntity(
                null, grammar, embedding.embedding(), embedding.embeddingModel(), null);
        entityManager.persist(entity);
        entityManager.flush();
        return toModel(entity);
    }

    @Override
    @Transactional
    public void deleteByGrammarId(long grammarId) {
        embeddingRepository.deleteById(grammarId);
    }

    private GrammarEmbedding toModel(GrammarEmbeddingEntity entity) {
        return new GrammarEmbedding(
                entity.getGrammarId(), entity.getEmbedding(), entity.getEmbeddingModel(), entity.getCreatedAt());
    }
}
