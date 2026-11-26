package com.fkhr.languagemate.document.management.model;

import java.time.Instant;
import java.util.List;

public record DocumentChunk(
        Long id,
        long analysisId,
        String content,
        float[] embedding,
        String embeddingModel,
        int chunkIndex,
        Integer pageNumber,
        List<Integer> lessonNumbers,
        Instant createdAt) {
}
