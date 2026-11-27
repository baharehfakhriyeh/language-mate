package com.fkhr.languagemate.infrastructure.persistence.document.repository;

import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentChunkEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JpaDocumentChunkRepository extends JpaRepository<DocumentChunkEntity, Long> {

    List<DocumentChunkEntity> findAllByAnalysis_IdOrderByChunkIndexAsc(long analysisId);
}
