package com.fkhr.languagemate.infrastructure.persistence.knowledge.repository;

import com.fkhr.languagemate.infrastructure.persistence.entity.GrammarEmbeddingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaGrammarEmbeddingRepository extends JpaRepository<GrammarEmbeddingEntity, Long> {
}
