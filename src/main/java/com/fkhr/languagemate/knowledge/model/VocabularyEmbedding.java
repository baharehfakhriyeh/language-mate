package com.fkhr.languagemate.knowledge.model;

import java.time.Instant;

public record VocabularyEmbedding(
        long vocabularyId,
        float[] embedding,
        String embeddingModel,
        Instant createdAt) {
}
