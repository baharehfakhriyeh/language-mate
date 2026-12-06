package com.fkhr.languagemate.agent;

import com.fkhr.languagemate.application.service.DocumentAnalysisPreparationResult;
import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.fkhr.languagemate.document.processing.DocumentProcessingException;
import com.fkhr.languagemate.integration.ai.AiProviderException;
import com.fkhr.languagemate.semantic.DocumentContentRetrievalException;
import org.springframework.stereotype.Service;

import java.util.Objects;

/** Captures request-scoped settings and maps application results to Agent outcomes. */
@Service
public class AgentRequestService {

    private static final String GENERIC_FAILURE = "The request could not be completed. Please try again.";

    private final SettingsManagement settingsManagement;

    public AgentRequestService(SettingsManagement settingsManagement) {
        this.settingsManagement = Objects.requireNonNull(settingsManagement);
    }

    public AgentRequestContext begin(AgentRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new IllegalArgumentException("Request message must not be blank.");
        }
        return new AgentRequestContext(request.message(), settingsManagement.getRuntimeSettingsSnapshot());
    }

    public AgentResponse completed(String message) {
        return AgentResponse.completed(message);
    }

    public AgentResponse fromDocumentAnalysis(DocumentAnalysisPreparationResult result) {
        Objects.requireNonNull(result, "Document analysis result must not be null");
        return switch (result.status()) {
            case NEEDS_CLARIFICATION -> AgentResponse.needsClarification(result.message());
            case AWAITING_APPROVAL -> AgentResponse.awaitingApproval(result.message(), result.pendingAnalysisId());
        };
    }

    public AgentResponse failed(Throwable failure) {
        if (failure == null) {
            return AgentResponse.failed(GENERIC_FAILURE);
        }
        String message = switch (failure) {
            case AiProviderException providerFailure -> providerFailure.getMessage();
            case DocumentContentRetrievalException ignored ->
                    "Textbook content retrieval failed. Please try again.";
            case DocumentProcessingException processingFailure -> processingFailure.getMessage();
            case IllegalArgumentException invalidRequest -> invalidRequest.getMessage();
            default -> GENERIC_FAILURE;
        };
        return AgentResponse.failed(message == null || message.isBlank() ? GENERIC_FAILURE : message);
    }
}
