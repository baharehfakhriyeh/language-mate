package com.fkhr.languagemate.mcp;

import com.fkhr.languagemate.agent.AgentRequest;
import com.fkhr.languagemate.agent.AgentResponse;
import com.fkhr.languagemate.agent.LanguageMateAgent;
import com.fkhr.languagemate.application.service.AnalysisApprovalResult;
import com.fkhr.languagemate.application.service.AnalysisApprovalService;
import com.fkhr.languagemate.application.service.DocumentMetadataApplicationService;
import com.fkhr.languagemate.application.service.SettingsApplicationService;
import com.fkhr.languagemate.application.service.SettingsApplicationService.SettingsView;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LanguageMateMcpToolsTest {

    @Test
    void givenMcpTools_whenInspecting_thenExposesExactlyTheSevenDocumentedTools() {
        assertThat(List.of(LanguageMateMcpTools.class.getDeclaredMethods()).stream()
                .filter(method -> method.isAnnotationPresent(McpTool.class))
                .map(method -> method.getAnnotation(McpTool.class).name())
                .toList())
                .containsExactlyInAnyOrder("process_request", "get_document_metadata", "approve_analysis",
                        "reject_analysis", "get_settings", "change_active_language", "change_active_ai_provider");
    }

    @Test
    void givenProcessRequest_whenInvoked_thenDelegatesToAgentAndPreservesOutcome() {
        LanguageMateAgent agent = mock(LanguageMateAgent.class);
        AgentResponse expected = AgentResponse.awaitingApproval("Review the proposal.", "pending-1");
        when(agent.process(new AgentRequest("Analyse this"))).thenReturn(expected);
        LanguageMateMcpTools tools = tools(agent, mock(DocumentMetadataApplicationService.class),
                mock(AnalysisApprovalService.class), mock(SettingsApplicationService.class));

        assertThat(tools.processRequest("Analyse this")).isEqualTo(expected);
    }

    @Test
    void givenSafeProviderFailure_whenInvoked_thenReturnsActionableSanitizedFailure() {
        LanguageMateAgent agent = mock(LanguageMateAgent.class);
        when(agent.process(new AgentRequest("request")))
                .thenReturn(AgentResponse.failed(
                        "Gemini chat request failed. Check provider credentials, model configuration, rate limits, "
                                + "network connectivity, and service availability."));
        LanguageMateMcpTools tools = tools(agent, mock(DocumentMetadataApplicationService.class),
                mock(AnalysisApprovalService.class), mock(SettingsApplicationService.class));

        assertThat(tools.processRequest("request"))
                .isEqualTo(AgentResponse.failed(
                        "Gemini chat request failed. Check provider credentials, model configuration, rate limits, "
                                + "network connectivity, and service availability."));
    }

    @Test
    void givenUnexpectedAgentFailure_whenInvoked_thenHidesInternalDetails() {
        LanguageMateAgent agent = mock(LanguageMateAgent.class);
        when(agent.process(new AgentRequest("request")))
                .thenReturn(AgentResponse.failed("sensitive provider explanation"));
        LanguageMateMcpTools tools = tools(agent, mock(DocumentMetadataApplicationService.class),
                mock(AnalysisApprovalService.class), mock(SettingsApplicationService.class));

        assertThat(tools.processRequest("request"))
                .isEqualTo(AgentResponse.failed("The operation could not be completed. Please try again."));
    }

    @Test
    void givenExactFilename_whenInvoked_thenReturnsMetadataFromApplicationService() {
        DocumentMetadataApplicationService metadataService = mock(DocumentMetadataApplicationService.class);
        when(metadataService.findByExactName("Book.pdf")).thenReturn(List.of(
                new DriveFileMetadata("id-1", "Book.pdf", "application/pdf", "link", 42L)));
        LanguageMateMcpTools tools = tools(mock(LanguageMateAgent.class), metadataService,
                mock(AnalysisApprovalService.class), mock(SettingsApplicationService.class));

        assertThat(tools.getDocumentMetadata("Book.pdf").documents()).containsExactly(
                new LanguageMateMcpTools.DocumentMetadata("id-1", "Book.pdf", "application/pdf", "link", 42L));
    }

    @Test
    void givenPartialFilename_whenInvoked_thenDoesNotSelectSimilarDocument() {
        DocumentMetadataApplicationService metadataService = mock(DocumentMetadataApplicationService.class);
        when(metadataService.findByExactName("German")).thenReturn(List.of());
        LanguageMateMcpTools tools = tools(mock(LanguageMateAgent.class), metadataService,
                mock(AnalysisApprovalService.class), mock(SettingsApplicationService.class));

        assertThat(tools.getDocumentMetadata("German").documents()).isEmpty();
        verify(metadataService).findByExactName("German");
    }

    @Test
    void givenApprovalId_whenInvoked_thenDelegatesAndReturnsPersistenceSummary() {
        AnalysisApprovalService approvalService = mock(AnalysisApprovalService.class);
        when(approvalService.approve("pending-1")).thenReturn(new AnalysisApprovalResult(12, 2, 3, 1));
        LanguageMateMcpTools tools = tools(mock(LanguageMateAgent.class),
                mock(DocumentMetadataApplicationService.class), approvalService,
                mock(SettingsApplicationService.class));

        assertThat(tools.approveAnalysis("pending-1"))
                .isEqualTo(new LanguageMateMcpTools.ApprovalResponse("SUCCESS", 12L, 2, 3, 1, null, null));
    }

    @Test
    void givenRejectionId_whenInvoked_thenDelegatesToApprovalApplicationService() {
        AnalysisApprovalService approvalService = mock(AnalysisApprovalService.class);
        LanguageMateMcpTools tools = tools(mock(LanguageMateAgent.class),
                mock(DocumentMetadataApplicationService.class), approvalService,
                mock(SettingsApplicationService.class));

        assertThat(tools.rejectAnalysis("pending-1").status()).isEqualTo("SUCCESS");
        verify(approvalService).reject("pending-1");
    }

    @Test
    void givenProviderChange_whenInvoked_thenDelegatesAndReturnsCurrentSettings() {
        SettingsApplicationService settingsService = mock(SettingsApplicationService.class);
        when(settingsService.changeActiveAiProvider("GROQ"))
                .thenReturn(new SettingsView(1, "de", "German", "GROQ"));
        LanguageMateMcpTools tools = tools(mock(LanguageMateAgent.class),
                mock(DocumentMetadataApplicationService.class), mock(AnalysisApprovalService.class), settingsService);

        assertThat(tools.changeActiveAiProvider("GROQ").activeAiProvider()).isEqualTo("GROQ");
        verify(settingsService).changeActiveAiProvider("GROQ");
    }

    @Test
    void givenSettingsReadAndLanguageChange_whenInvoked_thenDelegatesAndReturnsUpdatedSettings() {
        SettingsApplicationService settingsService = mock(SettingsApplicationService.class);
        SettingsView german = new SettingsView(1, "de", "German", "GEMINI");
        SettingsView english = new SettingsView(2, "en", "English", "GEMINI");
        when(settingsService.getSettings()).thenReturn(german);
        when(settingsService.changeActiveLanguage(2)).thenReturn(english);
        LanguageMateMcpTools tools = tools(mock(LanguageMateAgent.class),
                mock(DocumentMetadataApplicationService.class), mock(AnalysisApprovalService.class), settingsService);

        assertThat(tools.getSettings().activeLanguageName()).isEqualTo("German");
        assertThat(tools.changeActiveLanguage(2).activeLanguageCode()).isEqualTo("en");
        verify(settingsService).changeActiveLanguage(2);
    }

    @Test
    void givenInvalidMetadataQuery_whenInvoked_thenReturnsValidationError() {
        LanguageMateMcpTools tools = tools(mock(LanguageMateAgent.class),
                mock(DocumentMetadataApplicationService.class), mock(AnalysisApprovalService.class),
                mock(SettingsApplicationService.class));

        assertThat(tools.getDocumentMetadata(" ").errorCode()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void givenMetadataSearchFailure_whenInvoked_thenDoesNotExposeExceptionDetails() {
        DocumentMetadataApplicationService metadataService = mock(DocumentMetadataApplicationService.class);
        when(metadataService.findByExactName("Book.pdf"))
                .thenThrow(new IllegalStateException("secret provider response"));
        LanguageMateMcpTools tools = tools(mock(LanguageMateAgent.class), metadataService,
                mock(AnalysisApprovalService.class), mock(SettingsApplicationService.class));

        LanguageMateMcpTools.DocumentMetadataResponse response = tools.getDocumentMetadata("Book.pdf");

        assertThat(response.status()).isEqualTo("FAILED");
        assertThat(response.errorCode()).isEqualTo("EXTERNAL_INTEGRATION_ERROR");
        assertThat(response.message()).doesNotContain("secret provider response");
    }

    @Test
    void givenApprovalPersistenceFailure_whenInvoked_thenReturnsSanitizedFailure() {
        AnalysisApprovalService approvalService = mock(AnalysisApprovalService.class);
        when(approvalService.approve("pending-1")).thenThrow(new IllegalStateException("database password explanation"));
        LanguageMateMcpTools tools = tools(mock(LanguageMateAgent.class),
                mock(DocumentMetadataApplicationService.class), approvalService,
                mock(SettingsApplicationService.class));

        LanguageMateMcpTools.ApprovalResponse response = tools.approveAnalysis("pending-1");

        assertThat(response.status()).isEqualTo("FAILED");
        assertThat(response.errorCode()).isEqualTo("CONFLICT_OR_PERSISTENCE_ERROR");
        assertThat(response.message()).doesNotContain("database password explanation");
    }

    @Test
    void givenUnknownPendingAnalysis_whenRejecting_thenReturnsNotFoundWithoutStackTrace() {
        AnalysisApprovalService approvalService = mock(AnalysisApprovalService.class);
        doThrow(new IllegalArgumentException("Pending analysis not found: missing-id"))
                .when(approvalService).reject("missing-id");
        LanguageMateMcpTools tools = tools(mock(LanguageMateAgent.class),
                mock(DocumentMetadataApplicationService.class), approvalService,
                mock(SettingsApplicationService.class));

        LanguageMateMcpTools.OperationResponse response = tools.rejectAnalysis("missing-id");

        assertThat(response.status()).isEqualTo("FAILED");
        assertThat(response.errorCode()).isEqualTo("NOT_FOUND_OR_INVALID");
        assertThat(response.message()).contains("Pending analysis not found").doesNotContain("at ");
    }

    private LanguageMateMcpTools tools(
            LanguageMateAgent agent,
            DocumentMetadataApplicationService metadata,
            AnalysisApprovalService approval,
            SettingsApplicationService settings) {
        return new LanguageMateMcpTools(agent, metadata, approval, settings);
    }
}
