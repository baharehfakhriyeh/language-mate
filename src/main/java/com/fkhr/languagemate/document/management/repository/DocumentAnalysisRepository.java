package com.fkhr.languagemate.document.management.repository;

import com.fkhr.languagemate.document.management.model.DocumentAnalysis;

import java.util.List;
import java.util.Optional;

public interface DocumentAnalysisRepository {

    Optional<DocumentAnalysis> findById(long id);

    List<DocumentAnalysis> findByDocumentId(long documentId);

    DocumentAnalysis save(DocumentAnalysis analysis);

    void deleteById(long id);
}
