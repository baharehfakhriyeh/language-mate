package com.fkhr.languagemate.infrastructure.persistence.knowledge.repository;

import com.fkhr.languagemate.infrastructure.persistence.entity.GrammarEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JpaGrammarRepository extends JpaRepository<GrammarEntity, Long> {

    Optional<GrammarEntity> findByLanguage_IdAndNormalizedTitle(int languageId, String normalizedTitle);
}
