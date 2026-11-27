package com.fkhr.languagemate.infrastructure.persistence.knowledge.repository;

import com.fkhr.languagemate.infrastructure.persistence.entity.VocabularyEmbeddingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaVocabularyEmbeddingRepository extends JpaRepository<VocabularyEmbeddingEntity, Long> {
}
