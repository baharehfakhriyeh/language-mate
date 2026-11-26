package com.fkhr.languagemate.knowledge.repository;

import com.fkhr.languagemate.knowledge.model.GrammarEmbedding;

import java.util.Optional;

public interface GrammarEmbeddingRepository {

    Optional<GrammarEmbedding> findByGrammarId(long grammarId);

    GrammarEmbedding save(GrammarEmbedding embedding);

    void deleteByGrammarId(long grammarId);
}
