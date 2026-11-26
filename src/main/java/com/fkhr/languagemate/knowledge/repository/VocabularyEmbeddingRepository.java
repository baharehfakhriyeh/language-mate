package com.fkhr.languagemate.knowledge.repository;

import com.fkhr.languagemate.knowledge.model.VocabularyEmbedding;

import java.util.Optional;

public interface VocabularyEmbeddingRepository {

    Optional<VocabularyEmbedding> findByVocabularyId(long vocabularyId);

    VocabularyEmbedding save(VocabularyEmbedding embedding);

    void deleteByVocabularyId(long vocabularyId);
}
