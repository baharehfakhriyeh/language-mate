package com.fkhr.languagemate.semantic.repository;

import com.fkhr.languagemate.document.management.model.DocumentChunk;

import java.util.List;

public interface DocumentChunkSemanticSearchRepository {

    List<DocumentChunk> findSimilar(
            float[] queryEmbedding,
            Long documentId,
            Long analysisId,
            Integer pageNumber,
            List<Integer> lessonNumbers,
            int limit);
}
