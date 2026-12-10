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
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/** External MCP operations. This boundary validates inputs and delegates to application use cases. */
@Component
public class LanguageMateMcpTools {

    private static final Logger LOGGER = LoggerFactory.getLogger(LanguageMateMcpTools.class);
    private static final String GENERIC_FAILURE = "The operation could not be completed. Please try again.";

    private final LanguageMateAgent agent;
    private final DocumentMetadataApplicationService documentMetadataService;
    private final AnalysisApprovalService analysisApprovalService;
    private final SettingsApplicationService settingsService;

    public LanguageMateMcpTools(
            LanguageMateAgent agent,
            DocumentMetadataApplicationService documentMetadataService,
            AnalysisApprovalService analysisApprovalService,
            SettingsApplicationService settingsService) {
        this.agent = Objects.requireNonNull(agent);
        this.documentMetadataService = Objects.requireNonNull(documentMetadataService);
        this.analysisApprovalService = Objects.requireNonNull(analysisApprovalService);
        this.settingsService = Objects.requireNonNull(settingsService);
    }

    @McpTool(name = "process_request", description = "Send a natural-language request to LanguageMate.",
            generateOutputSchema = true)
    public AgentResponse processRequest(
            @McpToolParam(description = "Natural-language user request") String request) {
        AgentResponse response = agent.process(new AgentRequest(request));
        if (response.outcome() == com.fkhr.languagemate.agent.AgentOutcome.FAILED) {
            if (isSafeProviderFailure(response.message())) {
                return response;
            }
            return AgentResponse.failed(GENERIC_FAILURE);
        }
        return response;
    }

    private static boolean isSafeProviderFailure(String message) {
        return message != null && (message.startsWith("Gemini chat request failed.")
                || message.startsWith("Groq chat request failed."));
    }

    @McpTool(name = "get_document_metadata",
            description = "Get metadata for a supported Google Drive document by its exact full filename, including extension.",
            generateOutputSchema = true)
    public DocumentMetadataResponse getDocumentMetadata(
            @McpToolParam(description = "Exact full document filename, including extension") String query) {
        if (query == null || query.isBlank()) {
            return DocumentMetadataResponse.failure("VALIDATION_ERROR", "Document filename must not be blank.");
        }
        try {
            List<DocumentMetadata> documents = documentMetadataService.findByExactName(query).stream()
                    .map(DocumentMetadata::from)
                    .toList();
            return DocumentMetadataResponse.success(documents);
        } catch (IllegalArgumentException exception) {
            LOGGER.debug("Document metadata request failed validation", exception);
            return DocumentMetadataResponse.failure("VALIDATION_ERROR", safeMessage(exception));
        } catch (RuntimeException exception) {
            LOGGER.debug("Document metadata request failed", exception);
            return DocumentMetadataResponse.failure("EXTERNAL_INTEGRATION_ERROR", GENERIC_FAILURE);
        }
    }

    @McpTool(name = "approve_analysis", description = "Approve and persist a pending document analysis.",
            generateOutputSchema = true)
    public ApprovalResponse approveAnalysis(
            @McpToolParam(description = "Identifier of the pending analysis") String pendingAnalysisId) {
        if (pendingAnalysisId == null || pendingAnalysisId.isBlank()) {
            return ApprovalResponse.failure("VALIDATION_ERROR", "Pending analysis ID must not be blank.");
        }
        try {
            AnalysisApprovalResult result = analysisApprovalService.approve(pendingAnalysisId);
            return ApprovalResponse.success(result);
        } catch (IllegalArgumentException exception) {
            LOGGER.debug("Analysis approval request failed validation", exception);
            return ApprovalResponse.failure("NOT_FOUND_OR_INVALID", safeMessage(exception));
        } catch (IllegalStateException exception) {
            LOGGER.debug("Analysis approval request failed", exception);
            return ApprovalResponse.failure("CONFLICT_OR_PERSISTENCE_ERROR", GENERIC_FAILURE);
        } catch (RuntimeException exception) {
            LOGGER.debug("Analysis approval request failed", exception);
            return ApprovalResponse.failure("PERSISTENCE_ERROR", GENERIC_FAILURE);
        }
    }

    @McpTool(name = "reject_analysis", description = "Reject a pending document analysis without saving it.",
            generateOutputSchema = true)
    public OperationResponse rejectAnalysis(
            @McpToolParam(description = "Identifier of the pending analysis") String pendingAnalysisId) {
        if (pendingAnalysisId == null || pendingAnalysisId.isBlank()) {
            return OperationResponse.failure("VALIDATION_ERROR", "Pending analysis ID must not be blank.");
        }
        try {
            analysisApprovalService.reject(pendingAnalysisId);
            return OperationResponse.success("Pending analysis rejected.");
        } catch (IllegalArgumentException exception) {
            LOGGER.debug("Analysis rejection request failed validation", exception);
            return OperationResponse.failure("NOT_FOUND_OR_INVALID", safeMessage(exception));
        } catch (RuntimeException exception) {
            LOGGER.debug("Analysis rejection request failed", exception);
            return OperationResponse.failure("CONFLICT_OR_PROCESSING_ERROR", GENERIC_FAILURE);
        }
    }

    @McpTool(name = "get_settings", description = "Get the active learning language and chat provider.",
            generateOutputSchema = true)
    public SettingsResponse getSettings() {
        try {
            return SettingsResponse.success(settingsService.getSettings());
        } catch (RuntimeException exception) {
            LOGGER.debug("Reading application settings failed", exception);
            return SettingsResponse.failure("SETTINGS_ERROR", GENERIC_FAILURE);
        }
    }

    @McpTool(name = "change_active_language", description = "Change the active learning language.",
            generateOutputSchema = true)
    public SettingsResponse changeActiveLanguage(
            @McpToolParam(description = "Supported language ID: 1 for German or 2 for English") int languageId) {
        try {
            return SettingsResponse.success(settingsService.changeActiveLanguage(languageId));
        } catch (IllegalArgumentException exception) {
            LOGGER.debug("Changing active language failed validation", exception);
            return SettingsResponse.failure("VALIDATION_ERROR", safeMessage(exception));
        } catch (RuntimeException exception) {
            LOGGER.debug("Changing active language failed", exception);
            return SettingsResponse.failure("PERSISTENCE_ERROR", GENERIC_FAILURE);
        }
    }

    @McpTool(name = "change_active_ai_provider",
            description = "Change the active chat provider for subsequent AI requests.", generateOutputSchema = true)
    public SettingsResponse changeActiveAiProvider(
            @McpToolParam(description = "Chat provider name: GEMINI or GROQ") String provider) {
        try {
            return SettingsResponse.success(settingsService.changeActiveAiProvider(provider));
        } catch (IllegalArgumentException exception) {
            LOGGER.debug("Changing active AI provider failed validation", exception);
            return SettingsResponse.failure("VALIDATION_ERROR", safeMessage(exception));
        } catch (RuntimeException exception) {
            LOGGER.debug("Changing active AI provider failed", exception);
            return SettingsResponse.failure("PERSISTENCE_ERROR", GENERIC_FAILURE);
        }
    }

    private static String safeMessage(IllegalArgumentException exception) {
        return exception.getMessage() == null || exception.getMessage().isBlank()
                ? "The supplied value is invalid." : exception.getMessage();
    }

    //todo: move records to dto package if possible.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DocumentMetadata(String driveFileId, String name, String mimeType, String webViewLink,
                                  @Nullable Long fileSize) {
        private static DocumentMetadata from(DriveFileMetadata metadata) {
            return new DocumentMetadata(metadata.driveFileId(), metadata.name(), metadata.mimeType(),
                    metadata.webViewLink(), metadata.fileSize());
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DocumentMetadataResponse(String status, List<DocumentMetadata> documents,
                                           @Nullable String errorCode, @Nullable String message) {
        private static DocumentMetadataResponse success(List<DocumentMetadata> documents) {
            return new DocumentMetadataResponse("SUCCESS", documents, null, null);
        }
        private static DocumentMetadataResponse failure(String code, String message) {
            return new DocumentMetadataResponse("FAILED", List.of(), code, message);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ApprovalResponse(String status, @Nullable Long analysisId, int savedChunkCount,
                                   int savedVocabularyCount, int savedGrammarCount, @Nullable String errorCode,
                                   @Nullable String message) {
        private static ApprovalResponse success(AnalysisApprovalResult result) {
            return new ApprovalResponse("SUCCESS", result.analysisId(), result.savedChunkCount(),
                    result.savedVocabularyCount(), result.savedGrammarCount(), null, null);
        }
        private static ApprovalResponse failure(String code, String message) {
            return new ApprovalResponse("FAILED", null, 0, 0, 0, code, message);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OperationResponse(String status, String message, @Nullable String errorCode) {
        private static OperationResponse success(String message) {
            return new OperationResponse("SUCCESS", message, null);
        }
        private static OperationResponse failure(String code, String message) {
            return new OperationResponse("FAILED", message, code);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record SettingsResponse(String status, @Nullable Integer activeLanguageId,
                                   @Nullable String activeLanguageCode, @Nullable String activeLanguageName,
                                   @Nullable String activeAiProvider, @Nullable String errorCode,
                                   @Nullable String message) {
        private static SettingsResponse success(SettingsView settings) {
            return new SettingsResponse("SUCCESS", settings.activeLanguageId(), settings.activeLanguageCode(),
                    settings.activeLanguageName(), settings.activeAiProvider(), null, null);
        }
        private static SettingsResponse failure(String code, String message) {
            return new SettingsResponse("FAILED", null, null, null, null, code, message);
        }
    }
}
