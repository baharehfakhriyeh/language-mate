package com.fkhr.languagemate.semantic.repository;

import com.fkhr.languagemate.knowledge.model.Grammar;

import java.util.List;

public interface GrammarSemanticSearchRepository {

    List<Grammar> findSimilar(
            float[] queryEmbedding,
            int languageId,
            Long analysisId,
            Integer lessonNumber,
            int limit);
}
