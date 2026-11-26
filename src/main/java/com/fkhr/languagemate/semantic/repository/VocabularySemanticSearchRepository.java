package com.fkhr.languagemate.semantic.repository;

import com.fkhr.languagemate.knowledge.model.Vocabulary;

import java.util.List;

public interface VocabularySemanticSearchRepository {

    List<Vocabulary> findSimilar(
            float[] queryEmbedding,
            int languageId,
            Long wordTypeId,
            Long analysisId,
            Integer lessonNumber,
            int limit);
}
