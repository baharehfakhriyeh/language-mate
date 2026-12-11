package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.application.pending.PendingAnalysis;
import com.fkhr.languagemate.application.workflow.documentanalysis.PreparedDocumentAnalysis;
import com.fkhr.languagemate.document.management.DocumentManagement;
import com.fkhr.languagemate.document.management.model.Document;
import com.fkhr.languagemate.document.management.model.DocumentAnalysis;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import com.fkhr.languagemate.document.processing.PreparedDocumentChunk;
import com.fkhr.languagemate.knowledge.GrammarManagement;
import com.fkhr.languagemate.knowledge.VocabularyManagement;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/** Persists one approved analysis inside a single application-level transaction. */
@Service
public class ApprovedAnalysisPersistence {

    private final DocumentManagement documentManagement;
    private final VocabularyManagement vocabularyManagement;
    private final GrammarManagement grammarManagement;

    public ApprovedAnalysisPersistence(
            DocumentManagement documentManagement,
            VocabularyManagement vocabularyManagement,
            GrammarManagement grammarManagement) {
        this.documentManagement = Objects.requireNonNull(documentManagement);
        this.vocabularyManagement = Objects.requireNonNull(vocabularyManagement);
        this.grammarManagement = Objects.requireNonNull(grammarManagement);
    }

    @Transactional
    public AnalysisApprovalResult persist(PendingAnalysis pendingAnalysis) {
        Objects.requireNonNull(pendingAnalysis, "Pending analysis must not be null");
        if (pendingAnalysis.state() != PendingAnalysis.State.APPROVING) {
            throw new IllegalStateException("Pending analysis must be claimed for approval before persistence");
        }

        PreparedDocumentAnalysis prepared = pendingAnalysis.preparedAnalysis();
        DocumentScopeRequest scope = pendingAnalysis.scope();
        Long documentId = null;
        if (pendingAnalysis.document() != null) {
            Document document = documentManagement.findOrCreate(pendingAnalysis.document());
            documentId = requireId(document.id(), "Document");
        }
        DocumentAnalysis analysis = documentManagement.saveAnalysis(new DocumentAnalysis(
                null,
                documentId,
                scope != null && scope.type() == DocumentScopeRequest.Type.PAGE_RANGE ? scope.pageStart() : null,
                scope != null && scope.type() == DocumentScopeRequest.Type.PAGE_RANGE ? scope.pageEnd() : null,
                scope == null ? null : lessonNumbers(scope, prepared),
                scope == null || scope.type() == DocumentScopeRequest.Type.WHOLE_DOCUMENT,
                null));
        long analysisId = requireId(analysis.id(), "Document analysis");

        List<DocumentChunk> chunks = prepared.chunks().stream()
                .map(embeddedChunk -> toDocumentChunk(analysisId, embeddedChunk))
                .toList();
        documentManagement.saveChunks(chunks);

        int savedVocabularyCount = 0;
        for (PreparedDocumentAnalysis.PreparedVocabulary candidate : prepared.vocabulary()) {
            long wordTypeId = vocabularyManagement.resolveWordTypeId(candidate.wordType());
            Vocabulary vocabulary = new Vocabulary(
                    null,
                    prepared.languageId(),
                    wordTypeId,
                    analysisId,
                    candidate.word(),
                    null,
                    candidate.article(),
                    candidate.pluralForm(),
                    candidate.translations(),
                    candidate.examples(),
                    null,
                    null);
            if (vocabularyManagement.createWithPreparedEmbeddingIfAbsent(
                    vocabulary, candidate.embedding(), candidate.embeddingModel()).isPresent()) {
                savedVocabularyCount++;
            }
        }

        int savedGrammarCount = 0;
        for (PreparedDocumentAnalysis.PreparedGrammar candidate : prepared.grammar()) {
            Grammar grammar = new Grammar(
                    null,
                    prepared.languageId(),
                    analysisId,
                    candidate.title(),
                    null,
                    candidate.explanation(),
                    null,
                    null);
            if (grammarManagement.createWithPreparedEmbeddingIfAbsent(
                    grammar, candidate.embedding(), candidate.embeddingModel()).isPresent()) {
                savedGrammarCount++;
            }
        }

        return new AnalysisApprovalResult(
                analysisId, chunks.size(), savedVocabularyCount, savedGrammarCount);
    }

    private DocumentChunk toDocumentChunk(
            long analysisId,
            PreparedDocumentAnalysis.EmbeddedDocumentChunk embeddedChunk) {
        PreparedDocumentChunk source = embeddedChunk.source();
        return new DocumentChunk(
                null,
                analysisId,
                source.content(),
                embeddedChunk.embedding(),
                embeddedChunk.embeddingModel(),
                source.chunkIndex(),
                source.pageNumber(),
                source.lessonNumbers(),
                null);
    }

    private List<Integer> lessonNumbers(DocumentScopeRequest scope, PreparedDocumentAnalysis prepared) {
        if (scope.type() == DocumentScopeRequest.Type.LESSONS) {
            return scope.lessonNumbers().stream().sorted().toList();
        }
        List<Integer> knownLessons = prepared.chunks().stream()
                .flatMap(chunk -> chunk.source().lessonNumbers() == null
                        ? Stream.empty()
                        : chunk.source().lessonNumbers().stream())
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
        return knownLessons.isEmpty() ? null : knownLessons;
    }

    private long requireId(Long id, String recordName) {
        if (id == null) {
            throw new IllegalStateException(recordName + " was saved without a generated ID");
        }
        return id;
    }
}
