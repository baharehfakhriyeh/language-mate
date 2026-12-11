package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.application.pending.PendingAnalysis;

import java.util.List;

/** Application-level result of preparing an analysis, before any approval persistence. */
public record DocumentAnalysisPreparationResult(
        Status status,
        String message,
        String pendingAnalysisId,
        List<VocabularyPreview> vocabulary,
        List<GrammarPreview> grammar,
        List<VocabularyPreview> duplicates) {

    public DocumentAnalysisPreparationResult {
        vocabulary = List.copyOf(vocabulary);
        grammar = List.copyOf(grammar);
        duplicates = List.copyOf(duplicates);
    }

    public DocumentAnalysisPreparationResult(Status status, String message, String pendingAnalysisId,
            List<VocabularyPreview> vocabulary, List<GrammarPreview> grammar) {
        this(status, message, pendingAnalysisId, vocabulary, grammar, List.of());
    }

    public static DocumentAnalysisPreparationResult needsClarification(String message) {
        return new DocumentAnalysisPreparationResult(Status.NEEDS_CLARIFICATION, message, null, List.of(), List.of(), List.of());
    }

    public static DocumentAnalysisPreparationResult awaitingApproval(PendingAnalysis pendingAnalysis) {
        return new DocumentAnalysisPreparationResult(Status.AWAITING_APPROVAL,
                "Analysis is prepared and awaits approval.", pendingAnalysis.id(),
                pendingAnalysis.preparedAnalysis().vocabulary().stream()
                        .map(candidate -> new VocabularyPreview(candidate.word(), candidate.wordType(),
                                candidate.translations(), candidate.examples()))
                        .toList(),
                pendingAnalysis.preparedAnalysis().grammar().stream()
                        .map(candidate -> new GrammarPreview(candidate.title(), candidate.explanation()))
                        .toList(), List.of());
    }

    public static DocumentAnalysisPreparationResult awaitingApproval(
            PendingAnalysis pendingAnalysis, List<VocabularyPreview> duplicates) {
        DocumentAnalysisPreparationResult base = awaitingApproval(pendingAnalysis);
        return new DocumentAnalysisPreparationResult(base.status(), base.message(), base.pendingAnalysisId(),
                base.vocabulary(), base.grammar(), duplicates);
    }

    public record VocabularyPreview(String word, String wordType, List<String> translations, List<String> examples) {
        public VocabularyPreview {
            translations = List.copyOf(translations);
            examples = List.copyOf(examples);
        }
    }

    public record GrammarPreview(String title, String explanation) {
    }

    public enum Status {
        NEEDS_CLARIFICATION,
        AWAITING_APPROVAL
    }
}
