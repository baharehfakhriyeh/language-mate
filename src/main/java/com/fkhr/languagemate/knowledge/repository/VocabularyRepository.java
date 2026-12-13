package com.fkhr.languagemate.knowledge.repository;

import com.fkhr.languagemate.knowledge.model.Vocabulary;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

public interface VocabularyRepository {

    Optional<Vocabulary> findById(long id);

    Optional<Vocabulary> findByLanguageIdAndNormalizedWordAndWordTypeId(
            int languageId,
            String normalizedWord,
            long wordTypeId);

    List<Vocabulary> findByFilters(
            int languageId,
            Long wordTypeId,
            Long analysisId,
            Integer lessonNumber);

    List<Vocabulary> findByFilters(int languageId, Long wordTypeId, Long analysisId, Integer lessonNumber,
            Instant createdAtFrom, Instant createdAtBefore, boolean recentFirst, Integer limit);

    Vocabulary save(Vocabulary vocabulary);

    void deleteById(long id);
}
