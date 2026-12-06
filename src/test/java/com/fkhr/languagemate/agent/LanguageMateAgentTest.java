package com.fkhr.languagemate.agent;

import com.fkhr.languagemate.application.service.DocumentAnalysisApplicationService;
import com.fkhr.languagemate.application.service.DocumentAnalysisPreparationResult;
import com.fkhr.languagemate.application.service.KnowledgeApplicationService;
import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;
import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.integration.ai.AiChatClientProvider;
import com.fkhr.languagemate.semantic.DocumentContentRetrievalException;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LanguageMateAgentTest {

    @Test
    void givenGroqRequest_whenProcessing_thenUsesSnapshotProviderAndReturnsModelResponse() {
        AgentRequestService requestService = requestServiceFor(
                new RuntimeSettingsSnapshot(2, SettingsManagement.ChatProvider.GROQ));
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec responseSpec = mock(ChatClient.CallResponseSpec.class);
        when(provider.clientFor(SettingsManagement.ChatProvider.GROQ)).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user("Explain this sentence")).thenReturn(requestSpec);
        when(requestSpec.tools(any(Object[].class))).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(responseSpec);
        when(responseSpec.content()).thenReturn("Here is the explanation.");
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), mock(KnowledgeApplicationService.class), requestService);

        AgentResponse response = agent.process(new AgentRequest("Explain this sentence"));

        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).isEqualTo("Here is the explanation.");
        verify(provider).clientFor(SettingsManagement.ChatProvider.GROQ);
        verify(requestSpec).tools(any(Object[].class));
        ArgumentCaptor<String> systemPrompt = ArgumentCaptor.forClass(String.class);
        verify(requestSpec).system(systemPrompt.capture());
        assertThat(systemPrompt.getValue()).contains("active learning language for this request is English",
                "Respond in the active learning language");
    }

    @Test
    void givenModelRequestsTwoTools_whenProcessing_thenSpringAiExecutesBothCallsBeforeFinalResponse() {
        assertThat(toolCall("find_grammar", "{}").hasToolCalls()).isTrue();
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("find_grammar", "{\"analysisId\":null,\"lessonNumber\":null}"),
                toolCall("find_grammar", "{\"analysisId\":null,\"lessonNumber\":null}"),
                message("Found grammar results."));
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        when(knowledge.findGrammar(1, null, null)).thenReturn(List.of());
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest("Find my saved grammar"));

        verify(chatModel, times(3)).call(any(Prompt.class));
        ArgumentCaptor<Prompt> prompts = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, times(3)).call(prompts.capture());
        assertThat(prompts.getAllValues().get(0).toString())
                .contains("active learning language for this request is German",
                        "Respond in the active learning language");
        verify(knowledge, times(2)).findGrammar(1, null, null);
        assertThat(response.outcome()).withFailMessage("Failure was: %s", requestService.failure)
                .isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).isEqualTo("Found grammar results.");
    }

    @Test
    void givenTextbookQuestion_whenProcessing_thenRetrievesChunksAndPassesSourceContextToAnswerModel() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("search_document_content", """
                        {"query":"past tense","documentId":null,"analysisId":null,"pageNumber":null,
                         "lessonNumbers":null,"limit":5}
                        """),
                message("The passage describes the Perfekt tense (page 8)."));
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        DocumentChunk chunk = new DocumentChunk(17L, 9L, "The Perfekt is used for past events.",
                new float[0], "test", 3, 8, List.of(2), null);
        when(knowledge.searchDocumentChunks("past tense", null, null, null, null, 5))
                .thenReturn(List.of(chunk));
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest("What does my textbook say about past tense?"));

        ArgumentCaptor<Prompt> prompts = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, times(2)).call(prompts.capture());
        String answerPrompt = prompts.getAllValues().get(1).toString();
        assertThat(answerPrompt).contains("The Perfekt is used for past events.", "analysisId", "pageNumber", "lessonNumbers");
        assertThat(prompts.getAllValues().get(0).toString())
                .contains("Follow tool results exactly")
                .doesNotContain("search_document_content", "textbook retrieval", "Do not invent textbook details");
        verify(knowledge).searchDocumentChunks("past tense", null, null, null, null, 5);
        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).contains("page 8");
    }

    @Test
    void givenNoTextbookMatches_whenProcessing_thenKeepsNoMatchesDistinctFromRetrievalFailure() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("search_document_content", """
                        {"query":"subjunctive","documentId":null,"analysisId":null,"pageNumber":null,
                         "lessonNumbers":null,"limit":5}
                        """),
                message("No relevant saved textbook content was found."));
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        when(knowledge.searchDocumentChunks("subjunctive", null, null, null, null, 5)).thenReturn(List.of());
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest("What does my textbook say about subjunctive?"));

        ArgumentCaptor<Prompt> prompts = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, times(2)).call(prompts.capture());
        assertThat(prompts.getAllValues().get(1).toString()).contains("[]");
        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).contains("No relevant saved textbook content was found");
    }

    @Test
    void givenCombinedQuestionWithTextbookEvidence_whenProcessing_thenReturnsSeparatedSources() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(2, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("search_document_content", """
                        {"query":"Perfekt tense","documentId":null,"analysisId":null,"pageNumber":null,
                         "lessonNumbers":null,"limit":5}
                        """),
                message("From your textbook: Perfekt describes past events (page 8).\n"
                        + "Additional general examples: Ich habe gelernt. Wir sind gekommen."));
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        when(knowledge.searchDocumentChunks("Perfekt tense", null, null, null, null, 5))
                .thenReturn(List.of(new DocumentChunk(17L, 9L, "Perfekt describes past events.",
                        new float[0], "test", 3, 8, List.of(2), null)));
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest(
                "Explain Perfekt using my textbook and give me some extra examples."));

        verify(knowledge).searchDocumentChunks("Perfekt tense", null, null, null, null, 5);
        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).contains("From your textbook", "Additional general examples");
    }

    @Test
    void givenCombinedQuestionWithoutTextbookMatches_whenProcessing_thenKeepsGeneralAnswerSeparate() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("search_document_content", """
                        {"query":"Konjunktiv II","documentId":null,"analysisId":null,"pageNumber":null,
                         "lessonNumbers":null,"limit":5}
                        """),
                message("From your textbook: I couldn't find relevant saved content to confirm this.\n"
                        + "General explanation: Konjunktiv II can express hypothetical situations."));
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        when(knowledge.searchDocumentChunks("Konjunktiv II", null, null, null, null, 5)).thenReturn(List.of());
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest(
                "What does my textbook say about Konjunktiv II, and what is it generally used for?"));

        verify(knowledge).searchDocumentChunks("Konjunktiv II", null, null, null, null, 5);
        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).contains("couldn't find relevant saved content", "General explanation")
                .doesNotContain("The textbook says Konjunktiv II expresses hypothetical situations");
    }

    @Test
    void givenTextbookRetrievalFailure_whenProcessing_thenReturnsSpecificFailedOutcome() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("search_document_content", """
                        {"query":"subjunctive","documentId":null,"analysisId":null,"pageNumber":null,
                         "lessonNumbers":null,"limit":5}
                        """),
                message("Here is a guess about the textbook."));
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        when(knowledge.searchDocumentChunks("subjunctive", null, null, null, null, 5))
                .thenThrow(new DocumentContentRetrievalException(new IllegalStateException("storage unavailable")));
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest("What does my textbook say about subjunctive?"));

        assertThat(response.outcome()).isEqualTo(AgentOutcome.FAILED);
        assertThat(response.message()).isEqualTo("Textbook content retrieval failed. Please try again.");
        assertThat(response.message()).doesNotContain("guess");
    }

    @Test
    void givenAnalysisToolNeedsApproval_whenModelFinishes_thenPreservesApprovalOutcomeAndPendingId() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("prepare_document_analysis", """
                        {"fileName":"Book.pdf","scopeType":"WHOLE_DOCUMENT","confirmRepeat":false}
                        """),
                message("I prepared the analysis. Review it and approve with pending-42."));
        DocumentAnalysisApplicationService documentService = mock(DocumentAnalysisApplicationService.class);
        when(documentService.prepare(any(), eq(snapshot))).thenReturn(new DocumentAnalysisPreparationResult(
                DocumentAnalysisPreparationResult.Status.AWAITING_APPROVAL,
                "Analysis awaits approval.", "pending-42", List.of(), List.of()));
        LanguageMateAgent agent = new LanguageMateAgent(provider, documentService,
                mock(KnowledgeApplicationService.class), requestService);

        AgentResponse response = agent.process(new AgentRequest("Analyse Book.pdf"));

        verify(documentService).prepare(any(), eq(snapshot));
        assertThat(response.outcome()).withFailMessage("Failure was: %s", requestService.failure)
                .isEqualTo(AgentOutcome.AWAITING_APPROVAL);
        assertThat(response.pendingAnalysisId()).isEqualTo("pending-42");
        assertThat(response.message()).contains("Review it and approve");
    }

    @Test
    void givenProviderFailure_whenProcessing_thenReturnsFailedOutcome() {
        AgentRequestService requestService = requestServiceFor(
                new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI));
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI))
                .thenThrow(new IllegalStateException("secret configuration detail"));
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), mock(KnowledgeApplicationService.class), requestService);

        AgentResponse response = agent.process(new AgentRequest("Hello"));

        assertThat(response.outcome()).isEqualTo(AgentOutcome.FAILED);
        assertThat(response.message()).doesNotContain("secret");
    }

    private CapturingRequestService requestServiceFor(RuntimeSettingsSnapshot snapshot) {
        SettingsManagement settings = mock(SettingsManagement.class);
        when(settings.getRuntimeSettingsSnapshot()).thenReturn(snapshot);
        return new CapturingRequestService(settings);
    }

    private ChatResponse toolCall(String toolName, String arguments) {
        AssistantMessage assistantMessage = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall("call-1", "function", toolName, arguments)))
                .build();
        return new ChatResponse(List.of(new Generation(assistantMessage,
                ChatGenerationMetadata.builder().finishReason("TOOL_CALLS").build())));
    }

    private ChatResponse message(String content) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(content))));
    }

    private static final class CapturingRequestService extends AgentRequestService {
        private Throwable failure;

        private CapturingRequestService(SettingsManagement settingsManagement) {
            super(settingsManagement);
        }

        @Override
        public AgentResponse failed(Throwable failure) {
            this.failure = failure;
            return super.failed(failure);
        }
    }
}
