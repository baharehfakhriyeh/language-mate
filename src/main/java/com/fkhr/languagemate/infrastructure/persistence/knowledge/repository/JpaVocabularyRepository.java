package com.fkhr.languagemate.infrastructure.persistence.knowledge.repository;

import com.fkhr.languagemate.infrastructure.persistence.entity.VocabularyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JpaVocabularyRepository extends JpaRepository<VocabularyEntity, Long> {

    Optional<VocabularyEntity> findByLanguage_IdAndNormalizedWordAndWordType_Id(
            int languageId,
            String normalizedWord,
            long wordTypeId);
}
