package com.fkhr.languagemate.agent;

import com.fkhr.languagemate.application.service.DocumentAnalysisPreparationResult;
import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;
import com.fkhr.languagemate.application.settings.SettingsDefaultsProperties;
import com.fkhr.languagemate.application.settings.SettingsRepository;
import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.fkhr.languagemate.application.settings.model.Setting;
import com.fkhr.languagemate.document.processing.DocumentProcessingException;
import com.fkhr.languagemate.integration.ai.AiProviderException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

class AgentRequestServiceTest {

    @Test
    void givenRequest_whenBeginning_thenCapturesOneSettingsSnapshotAndNormalizesMessage() {
        SettingsManagement settings = mock(SettingsManagement.class);
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(2, SettingsManagement.ChatProvider.GROQ);
        when(settings.getRuntimeSettingsSnapshot()).thenReturn(snapshot);
        AgentRequestService service = new AgentRequestService(settings);

        AgentRequestContext context = service.begin(new AgentRequest("  Explain this sentence  "));

        assertThat(context.message()).isEqualTo("Explain this sentence");
        assertThat(context.settings()).isSameAs(snapshot);
        verify(settings, times(1)).getRuntimeSettingsSnapshot();
    }

    @Test
    void givenSettingsChangedAfterRequestStarts_whenReadingContext_thenKeepsOriginalSnapshot() {
        Map<String, Setting> stored = new HashMap<>();
        SettingsRepository repository = mock(SettingsRepository.class);
        when(repository.findByKey(anyString())).thenAnswer(invocation ->
                Optional.ofNullable(stored.get(invocation.getArgument(0))));
        when(repository.save(any())).thenAnswer(invocation -> {
            Setting setting = invocation.getArgument(0);
            stored.put(setting.key(), setting);
            return setting;
        });
        SettingsManagement settings = new SettingsManagement(repository,
                new SettingsDefaultsProperties(1, SettingsManagement.ChatProvider.GEMINI));
        settings.initialize();
        AgentRequestService service = new AgentRequestService(settings);

        AgentRequestContext context = service.begin(new AgentRequest("Explain this"));
        settings.setActiveLanguageId(2);
        settings.setActiveChatProvider(SettingsManagement.ChatProvider.GROQ);

        assertThat(context.settings()).isEqualTo(
                new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI));
        assertThat(settings.getRuntimeSettingsSnapshot()).isEqualTo(
                new RuntimeSettingsSnapshot(2, SettingsManagement.ChatProvider.GROQ));
    }

    @Test
    void givenMissingRequestMessage_whenBeginning_thenRejectsInvalidInput() {
        AgentRequestService service = new AgentRequestService(mock(SettingsManagement.class));

        assertThatThrownBy(() -> service.begin(new AgentRequest(" ")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    void givenClarificationResult_whenMapping_thenReturnsNeedsClarification() {
        AgentRequestService service = new AgentRequestService(mock(SettingsManagement.class));

        AgentResponse response = service.fromDocumentAnalysis(
                DocumentAnalysisPreparationResult.needsClarification("Please select a page range."));

        assertThat(response.outcome()).isEqualTo(AgentOutcome.NEEDS_CLARIFICATION);
        assertThat(response.message()).isEqualTo("Please select a page range.");
        assertThat(response.pendingAnalysisId()).isNull();
    }

    @Test
    void givenPendingAnalysisResult_whenMapping_thenReturnsApprovalOutcomeWithPendingId() {
        SettingsManagement settings = mock(SettingsManagement.class);
        AgentRequestService service = new AgentRequestService(settings);
        DocumentAnalysisPreparationResult result = new DocumentAnalysisPreparationResult(
                DocumentAnalysisPreparationResult.Status.AWAITING_APPROVAL, "Review the proposed entries.",
                "pending-123", java.util.List.of(), java.util.List.of());

        AgentResponse response = service.fromDocumentAnalysis(result);

        assertThat(response.outcome()).isEqualTo(AgentOutcome.AWAITING_APPROVAL);
        assertThat(response.pendingAnalysisId()).isEqualTo("pending-123");
        assertThat(response.message()).isEqualTo("Review the proposed entries.");
    }

    @Test
    void givenCompletedMessage_whenMapping_thenReturnsCompletedOutcome() {
        AgentRequestService service = new AgentRequestService(mock(SettingsManagement.class));

        AgentResponse response = service.completed("Here is the explanation.");

        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).isEqualTo("Here is the explanation.");
    }

    @Test
    void givenSafeProviderOrProcessingFailure_whenMapping_thenKeepsUsefulFailureMessage() {
        AgentRequestService service = new AgentRequestService(mock(SettingsManagement.class));

        AiProviderException providerFailure = mock(AiProviderException.class);
        when(providerFailure.getMessage()).thenReturn("Gemini chat request failed. Check provider credentials.");
        AgentResponse providerResponse = service.failed(providerFailure);
        AgentResponse processingResponse = service.failed(new DocumentProcessingException("Unsupported format."));

        assertThat(providerResponse.outcome()).isEqualTo(AgentOutcome.FAILED);
        assertThat(providerResponse.message()).contains("request failed");
        assertThat(processingResponse.message()).isEqualTo("Unsupported format.");
    }

    @Test
    void givenUnexpectedFailure_whenMapping_thenReturnsGenericMessageWithoutLeakingDetails() {
        AgentRequestService service = new AgentRequestService(mock(SettingsManagement.class));

        AgentResponse response = service.failed(new IllegalStateException("database password=secret"));

        assertThat(response.outcome()).isEqualTo(AgentOutcome.FAILED);
        assertThat(response.message()).isEqualTo("The request could not be completed. Please try again.");
        assertThat(response.message()).doesNotContain("secret");
    }
}
