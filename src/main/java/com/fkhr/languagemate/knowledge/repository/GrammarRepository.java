package com.fkhr.languagemate.knowledge.repository;

import com.fkhr.languagemate.knowledge.model.Grammar;

import java.util.List;
import java.util.Optional;

public interface GrammarRepository {

    Optional<Grammar> findById(long id);

    Optional<Grammar> findByLanguageIdAndNormalizedTitle(int languageId, String normalizedTitle);

    List<Grammar> findByFilters(int languageId, Long analysisId, Integer lessonNumber);

    Grammar save(Grammar grammar);

    void deleteById(long id);
}
