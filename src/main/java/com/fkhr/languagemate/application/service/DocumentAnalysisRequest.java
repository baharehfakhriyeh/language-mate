package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.document.processing.DocumentScopeRequest;

/** User-provided inputs for preparing a new document analysis. */
public record DocumentAnalysisRequest(String fileName, DocumentScopeRequest scope, String explanation, boolean confirmRepeat) {
    public DocumentAnalysisRequest {
        explanation = explanation == null ? "" : explanation;
    }
}
