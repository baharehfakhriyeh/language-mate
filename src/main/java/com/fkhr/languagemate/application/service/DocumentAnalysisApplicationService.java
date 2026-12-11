package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.application.pending.PendingAnalysis;
import com.fkhr.languagemate.application.pending.PendingAnalysisService;
import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;
import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.fkhr.languagemate.application.workflow.documentanalysis.DocumentAnalysisWorkflow;
import com.fkhr.languagemate.application.workflow.documentanalysis.PreparedDocumentAnalysis;
import com.fkhr.languagemate.document.management.DocumentManagement;
import com.fkhr.languagemate.document.processing.DocumentChunker;
import com.fkhr.languagemate.document.processing.DocumentContentExtractor;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import com.fkhr.languagemate.document.processing.DocumentScopeSelector;
import com.fkhr.languagemate.document.processing.DocumentScopeSelection;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import com.fkhr.languagemate.knowledge.VocabularyManagement;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Objects;

/** Coordinates document analysis preparation and pending approval through application-owned use cases. */
@Service
public class DocumentAnalysisApplicationService {

    private final GoogleDriveFileSearch fileSearch;
    private final DocumentContentExtractor contentExtractor;
    private final DocumentScopeSelector scopeSelector;
    private final DocumentChunker chunker;
    private final DocumentAnalysisWorkflow analysisWorkflow;
    private final SettingsManagement settingsManagement;
    private final DocumentManagement documentManagement;
    private final PendingAnalysisService pendingAnalysisService;
    private final VocabularyManagement vocabularyManagement;

    public DocumentAnalysisApplicationService(
            GoogleDriveFileSearch fileSearch,
            DocumentContentExtractor contentExtractor,
            DocumentScopeSelector scopeSelector,
            DocumentChunker chunker,
            DocumentAnalysisWorkflow analysisWorkflow,
            SettingsManagement settingsManagement,
            DocumentManagement documentManagement,
            PendingAnalysisService pendingAnalysisService,
            VocabularyManagement vocabularyManagement) {
        this.fileSearch = Objects.requireNonNull(fileSearch);
        this.contentExtractor = Objects.requireNonNull(contentExtractor);
        this.scopeSelector = Objects.requireNonNull(scopeSelector);
        this.chunker = Objects.requireNonNull(chunker);
        this.analysisWorkflow = Objects.requireNonNull(analysisWorkflow);
        this.settingsManagement = Objects.requireNonNull(settingsManagement);
        this.documentManagement = Objects.requireNonNull(documentManagement);
        this.pendingAnalysisService = Objects.requireNonNull(pendingAnalysisService);
        this.vocabularyManagement = Objects.requireNonNull(vocabularyManagement);
    }

    public DocumentAnalysisPreparationResult prepare(DocumentAnalysisRequest request) {
        return prepare(request, settingsManagement.getRuntimeSettingsSnapshot());
    }

    public DocumentAnalysisPreparationResult prepare(
            DocumentAnalysisRequest request,
            RuntimeSettingsSnapshot settingsSnapshot) {
        if (request == null || request.fileName() == null || request.fileName().isBlank()) {
            return DocumentAnalysisPreparationResult.needsClarification("Please specify the document name.");
        }
        Objects.requireNonNull(settingsSnapshot, "Runtime settings snapshot must not be null");
        DocumentScopeRequest scope = request.scope();
        if (scope == null) {
            return DocumentAnalysisPreparationResult.needsClarification(
                    "Please specify whether to analyse the whole document, selected lessons, or a page range.");
        }

        DriveFileMetadata metadata;
        try {
            metadata = fileSearch.findByName(request.fileName()).orElse(null);
        } catch (IOException exception) {
            if (exception.getMessage() != null && exception.getMessage().startsWith("Multiple files")) {
                return DocumentAnalysisPreparationResult.needsClarification(
                        "Several supported Google Drive documents match that name. Please identify the document.");
            }
            throw new IllegalStateException("Could not search Google Drive for the requested document.", exception);
        }
        if (metadata == null) {
            return DocumentAnalysisPreparationResult.needsClarification(
                    "No supported Google Drive document matched that name. Please clarify the document name.");
        }
        if (documentManagement.hasAnalysisForScope(metadata.driveFileId(), scope) && !request.confirmRepeat()) {
            return DocumentAnalysisPreparationResult.needsClarification(
                    "This document and scope have already been analysed. Confirm whether to create another analysis.");
        }

        var extracted = contentExtractor.extract(metadata.driveFileId(), metadata.name());
        DocumentScopeSelection selection = scopeSelector.select(extracted, scope);
        if (!selection.available()) {
            return DocumentAnalysisPreparationResult.needsClarification(selection.unavailableReason());
        }

        var chunks = chunker.chunk(selection);
        var structuredAnalysis = analysisWorkflow.analyze(request.explanation(), chunks, settingsSnapshot);
        PreparedDocumentAnalysis prepared = analysisWorkflow.prepare(structuredAnalysis, chunks, settingsSnapshot);
        PendingAnalysis pending = pendingAnalysisService.register(metadata, scope, prepared);
        return DocumentAnalysisPreparationResult.awaitingApproval(pending);
    }

    public DocumentAnalysisPreparationResult prepareKnowledge(
            String text, String explanation, RuntimeSettingsSnapshot settingsSnapshot) {
        if (text == null || text.isBlank()) {
            return DocumentAnalysisPreparationResult.needsClarification("Please provide text or a word list to analyse.");
        }
        Objects.requireNonNull(settingsSnapshot, "Runtime settings snapshot must not be null");
        DocumentScopeRequest wholeText = DocumentScopeRequest.wholeDocument();
        var selection = scopeSelector.select(
                new com.fkhr.languagemate.document.processing.ExtractedDocument(text, java.util.List.of()), wholeText);
        var chunks = chunker.chunk(selection);
        var structured = analysisWorkflow.analyze(Objects.requireNonNullElse(explanation, ""), chunks, settingsSnapshot);
        var prepared = analysisWorkflow.prepare(structured, chunks, settingsSnapshot);
        java.util.List<DocumentAnalysisPreparationResult.VocabularyPreview> duplicates = new java.util.ArrayList<>();
        java.util.List<com.fkhr.languagemate.application.workflow.documentanalysis.PreparedDocumentAnalysis.PreparedVocabulary> newCandidates =
                new java.util.ArrayList<>();
        for (var candidate : prepared.vocabulary()) {
            if (vocabularyManagement.exists(prepared.languageId(), candidate.word(), candidate.wordType())) {
                duplicates.add(new DocumentAnalysisPreparationResult.VocabularyPreview(
                        candidate.word(), candidate.wordType(), candidate.translations(), candidate.examples()));
            } else {
                newCandidates.add(candidate);
            }
        }
        var newPrepared = new PreparedDocumentAnalysis(
                prepared.languageId(), newCandidates, prepared.grammar(), prepared.chunks());
        PendingAnalysis pending = pendingAnalysisService.register(newPrepared);
        return DocumentAnalysisPreparationResult.awaitingApproval(pending, duplicates);
    }

}
