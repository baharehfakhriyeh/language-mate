package com.fkhr.languagemate.document.management.repository;

import com.fkhr.languagemate.document.management.model.DocumentChunk;

import java.util.Collection;
import java.util.List;

public interface DocumentChunkRepository {

    List<DocumentChunk> findByAnalysisId(long analysisId);

    List<DocumentChunk> saveAll(Collection<DocumentChunk> chunks);
}
