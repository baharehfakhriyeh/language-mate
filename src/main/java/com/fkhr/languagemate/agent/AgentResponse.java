package com.fkhr.languagemate.agent;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/** User-facing outcome returned after handling one Agent request. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AgentResponse(AgentOutcome outcome, String message, @Nullable String pendingAnalysisId) {

    public AgentResponse {
        Objects.requireNonNull(outcome, "Agent outcome must not be null");
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Agent response message must not be blank.");
        }
        if (outcome == AgentOutcome.AWAITING_APPROVAL
                && (pendingAnalysisId == null || pendingAnalysisId.isBlank())) {
            throw new IllegalArgumentException("An awaiting-approval response requires a pending analysis ID.");
        }
        if (outcome != AgentOutcome.AWAITING_APPROVAL && pendingAnalysisId != null) {
            throw new IllegalArgumentException("Only an awaiting-approval response may include a pending analysis ID.");
        }
    }

    public static AgentResponse completed(String message) {
        return new AgentResponse(AgentOutcome.COMPLETED, message, null);
    }

    public static AgentResponse needsClarification(String message) {
        return new AgentResponse(AgentOutcome.NEEDS_CLARIFICATION, message, null);
    }

    public static AgentResponse awaitingApproval(String message, String pendingAnalysisId) {
        return new AgentResponse(AgentOutcome.AWAITING_APPROVAL, message, pendingAnalysisId);
    }

    public static AgentResponse failed(String message) {
        return new AgentResponse(AgentOutcome.FAILED, message, null);
    }
}
