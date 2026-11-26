package com.fkhr.languagemate.knowledge.model;

import java.time.Instant;

public record GrammarEmbedding(
        long grammarId,
        float[] embedding,
        String embeddingModel,
        Instant createdAt) {
}
