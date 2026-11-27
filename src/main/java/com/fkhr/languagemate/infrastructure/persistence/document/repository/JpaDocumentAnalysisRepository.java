package com.fkhr.languagemate.infrastructure.persistence.document.repository;

import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentAnalysisEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JpaDocumentAnalysisRepository extends JpaRepository<DocumentAnalysisEntity, Long> {

    List<DocumentAnalysisEntity> findAllByDocument_IdOrderByIdAsc(long documentId);
}
