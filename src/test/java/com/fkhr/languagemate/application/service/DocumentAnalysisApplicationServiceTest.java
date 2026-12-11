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
import com.fkhr.languagemate.document.processing.DocumentScopeSelection;
import com.fkhr.languagemate.document.processing.DocumentScopeSelector;
import com.fkhr.languagemate.document.processing.ExtractedDocument;
import com.fkhr.languagemate.document.processing.ScopedTextSegment;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import com.fkhr.languagemate.knowledge.VocabularyManagement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DocumentAnalysisApplicationServiceTest {

    @Test
    void givenUserWordList_whenPreparingKnowledge_thenRegistersPendingWithoutDrivePersistence() {
        var structured = new DocumentAnalysisWorkflow.StructuredAnalysis(
                List.of(new DocumentAnalysisWorkflow.VocabularyCandidate(
                        "essen", "VERB", null, null, List.of("to eat"), List.of())), List.of());
        var prepared = new PreparedDocumentAnalysis(1,
                List.of(new PreparedDocumentAnalysis.PreparedVocabulary("essen", "VERB", null, null,
                        List.of("to eat"), List.of(), new float[]{0.1f}, "embedding-model")),
                List.of(), List.of());
        when(analysisWorkflow.analyze(eq(""), anyList(), eq(settings))).thenReturn(structured);
        when(analysisWorkflow.prepare(eq(structured), anyList(), eq(settings))).thenReturn(prepared);
        when(pendingAnalysisService.register(prepared)).thenReturn(new PendingAnalysis(
                "pending-text", null, null, prepared, PendingAnalysis.State.PENDING_APPROVAL));

        var result = service.prepareKnowledge("gut, essen", null, settings);

        assertThat(result.status()).isEqualTo(DocumentAnalysisPreparationResult.Status.AWAITING_APPROVAL);
        assertThat(result.pendingAnalysisId()).isEqualTo("pending-text");
        assertThat(result.vocabulary()).hasSize(1);
        verify(analysisWorkflow).analyze(eq(""), anyList(), eq(settings));
        verify(pendingAnalysisService).register(prepared);
        verifyNoInteractions(fileSearch, contentExtractor, documentManagement);
    }

    private GoogleDriveFileSearch fileSearch;
    private DocumentContentExtractor contentExtractor;
    private DocumentScopeSelector scopeSelector;
    private DocumentAnalysisWorkflow analysisWorkflow;
    private SettingsManagement settingsManagement;
    private DocumentManagement documentManagement;
    private PendingAnalysisService pendingAnalysisService;
    private DocumentAnalysisApplicationService service;
    private final DriveFileMetadata metadata = new DriveFileMetadata(
            "drive-123", "German A2.pdf", "application/pdf", "link", 200L);
    private final DocumentScopeRequest scope = DocumentScopeRequest.wholeDocument();
    private final RuntimeSettingsSnapshot settings =
            new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);

    @BeforeEach
    void setUp() throws Exception {
        fileSearch = mock(GoogleDriveFileSearch.class);
        contentExtractor = mock(DocumentContentExtractor.class);
        scopeSelector = mock(DocumentScopeSelector.class);
        analysisWorkflow = mock(DocumentAnalysisWorkflow.class);
        settingsManagement = mock(SettingsManagement.class);
        documentManagement = mock(DocumentManagement.class);
        pendingAnalysisService = mock(PendingAnalysisService.class);
        service = new DocumentAnalysisApplicationService(fileSearch, contentExtractor, scopeSelector,
                new DocumentChunker(), analysisWorkflow, settingsManagement, documentManagement, pendingAnalysisService,
                mock(VocabularyManagement.class));
        when(fileSearch.findByName("German A2.pdf")).thenReturn(Optional.of(metadata));
        when(documentManagement.hasAnalysisForScope("drive-123", scope)).thenReturn(false);
        when(settingsManagement.getRuntimeSettingsSnapshot()).thenReturn(settings);
        when(contentExtractor.extract("drive-123", "German A2.pdf"))
                .thenReturn(new ExtractedDocument("Guten Morgen", List.of()));
        when(scopeSelector.select(any(), eq(scope))).thenReturn(new DocumentScopeSelection(
                scope, true, null, List.of(new ScopedTextSegment("Guten Morgen", null, null))));
    }

    @Test
    void givenMissingScope_whenPreparing_thenAsksForClarificationBeforeDriveAccess() {
        DocumentAnalysisPreparationResult result = service.prepare(
                new DocumentAnalysisRequest("German A2.pdf", null, "", false));

        assertThat(result.status()).isEqualTo(DocumentAnalysisPreparationResult.Status.NEEDS_CLARIFICATION);
        verifyNoInteractions(fileSearch, contentExtractor, analysisWorkflow, pendingAnalysisService);
    }

    @Test
    void givenPreviouslyAnalysedScopeWithoutConfirmation_whenPreparing_thenAsksBeforeExtraction() throws Exception {
        when(documentManagement.hasAnalysisForScope("drive-123", scope)).thenReturn(true);

        DocumentAnalysisPreparationResult result = service.prepare(
                new DocumentAnalysisRequest("German A2.pdf", scope, "", false));

        assertThat(result.status()).isEqualTo(DocumentAnalysisPreparationResult.Status.NEEDS_CLARIFICATION);
        assertThat(result.message()).contains("already been analysed");
        verifyNoInteractions(contentExtractor, analysisWorkflow, pendingAnalysisService);
    }

    @Test
    void givenUnavailableRequestedScope_whenPreparing_thenDoesNotAnalyseOrRegisterPending() throws Exception {
        when(scopeSelector.select(any(), eq(scope))).thenReturn(
                new DocumentScopeSelection(scope, false, "Requested page range is unavailable.", List.of()));

        DocumentAnalysisPreparationResult result = service.prepare(
                new DocumentAnalysisRequest("German A2.pdf", scope, "", false));

        assertThat(result.status()).isEqualTo(DocumentAnalysisPreparationResult.Status.NEEDS_CLARIFICATION);
        assertThat(result.message()).contains("page range is unavailable");
        verifyNoInteractions(analysisWorkflow, pendingAnalysisService);
    }

    @Test
    void givenConfirmedRepeat_whenPreparing_thenUsesDriveIdAndRegistersPreparedAnalysis() throws Exception {
        DocumentAnalysisWorkflow.StructuredAnalysis structured =
                new DocumentAnalysisWorkflow.StructuredAnalysis(List.of(), List.of());
        PreparedDocumentAnalysis prepared = new PreparedDocumentAnalysis(1, List.of(), List.of(), List.of());
        PendingAnalysis pending = new PendingAnalysis("pending-1", metadata, scope, prepared,
                PendingAnalysis.State.PENDING_APPROVAL);
        when(documentManagement.hasAnalysisForScope("drive-123", scope)).thenReturn(true);
        String explanation = "Focus on interview vocabulary.";
        when(analysisWorkflow.analyze(eq(explanation), anyList(), eq(settings))).thenReturn(structured);
        when(analysisWorkflow.prepare(eq(structured), anyList(), eq(settings))).thenReturn(prepared);
        when(pendingAnalysisService.register(metadata, scope, prepared)).thenReturn(pending);

        DocumentAnalysisPreparationResult result = service.prepare(
                new DocumentAnalysisRequest("German A2.pdf", scope, explanation, true));

        assertThat(result.status()).isEqualTo(DocumentAnalysisPreparationResult.Status.AWAITING_APPROVAL);
        assertThat(result.pendingAnalysisId()).isEqualTo("pending-1");
        assertThat(result.vocabulary()).isEmpty();
        assertThat(result.grammar()).isEmpty();
        verify(contentExtractor).extract("drive-123", "German A2.pdf");
        verify(analysisWorkflow).analyze(eq(explanation), anyList(), eq(settings));
        verify(pendingAnalysisService).register(metadata, scope, prepared);
    }
}
