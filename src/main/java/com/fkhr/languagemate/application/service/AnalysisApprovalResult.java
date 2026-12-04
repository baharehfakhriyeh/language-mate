package com.fkhr.languagemate.application.service;

/** Summary returned after an approved analysis commits successfully. */
public record AnalysisApprovalResult(
        long analysisId,
        int savedChunkCount,
        int savedVocabularyCount,
        int savedGrammarCount) {
}
