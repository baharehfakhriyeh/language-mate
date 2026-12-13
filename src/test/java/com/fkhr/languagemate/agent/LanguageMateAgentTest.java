package com.fkhr.languagemate.agent;

import com.fkhr.languagemate.application.service.DocumentAnalysisApplicationService;
import com.fkhr.languagemate.application.service.DocumentAnalysisPreparationResult;
import com.fkhr.languagemate.application.service.KnowledgeApplicationService;
import com.fkhr.languagemate.application.service.VocabularyResult;
import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;
import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.integration.ai.AiChatClientProvider;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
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
    void givenParagraphRequestWithExactLessonAndCount_whenProcessing_thenUsesSavedVocabularySelection() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("find_vocabulary", """
                        {"wordTypeName":null,"analysisId":21,"lessonNumber":4,"startDate":null,"endDate":null,"timezone":null,"maximumResults":2}
                        """),
                message("Im Urlaub möchte ich reisen und ein neues Buch lesen."));
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        List<VocabularyResult> selectedWords = List.of(vocabularyResult(1L, "reisen"), vocabularyResult(2L, "lesen"));
        when(knowledge.findVocabulary(1, null, 21L, 4, null, null, null, 2)).thenReturn(selectedWords);
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest(
                "Write a short paragraph using 2 words from lesson 4, analysis 21."));

        ArgumentCaptor<Prompt> prompts = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, times(2)).call(prompts.capture());
        assertThat(prompts.getAllValues().get(1).toString()).contains("reisen", "lesen");
        verify(knowledge).findVocabulary(1, null, 21L, 4, null, null, null, 2);
        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).contains("reisen", "lesen");
    }

    @Test
    void givenExactDateVocabularyRequest_whenProcessing_thenUsesNormalizedDateAndClientTimezone() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GROQ);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GROQ)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("find_vocabulary", """
                        {"wordTypeName":"VERB","analysisId":null,"lessonNumber":null,
                         "startDate":"2026-12-09","endDate":"2026-12-09",
                         "timezone":"Asia/Yerevan","maximumResults":null}
                        """),
                message("You saved essen on 2026-12-09."));
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        when(knowledge.findVocabulary(1, "VERB", null, null,
                "2026-12-09", "2026-12-09", "Asia/Yerevan", null))
                .thenReturn(List.of(new VocabularyResult(
                        17L, "VERB", "essen", null, null, List.of("to eat"), List.of(), null)));
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest(
                "Retrieve all German verbs I learned on 9 December 2026"));

        verify(knowledge).findVocabulary(1, "VERB", null, null,
                "2026-12-09", "2026-12-09", "Asia/Yerevan", null);
        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).contains("essen");
    }

    @Test
    void givenUserTextPreparationRequest_whenProcessing_thenReturnsReviewAndPendingId() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("prepare_knowledge", """
                        {"text":"gut, essen","explanation":"Save both words"}
                        """),
                message("Review gut and essen, then approve with pending-text-1."));
        DocumentAnalysisApplicationService documentService = mock(DocumentAnalysisApplicationService.class);
        when(documentService.prepareKnowledge("gut, essen", "Save both words", snapshot)).thenReturn(
                new DocumentAnalysisPreparationResult(DocumentAnalysisPreparationResult.Status.AWAITING_APPROVAL,
                        "Analysis is prepared and awaits approval.", "pending-text-1",
                        List.of(new DocumentAnalysisPreparationResult.VocabularyPreview(
                                "gut", "ADJECTIVE", List.of("good"), List.of()),
                                new DocumentAnalysisPreparationResult.VocabularyPreview(
                                        "essen", "VERB", List.of("to eat"), List.of())), List.of()));
        LanguageMateAgent agent = new LanguageMateAgent(provider, documentService,
                mock(KnowledgeApplicationService.class), requestService);

        AgentResponse response = agent.process(new AgentRequest("Save the following words: gut, essen."));

        verify(documentService).prepareKnowledge("gut, essen", "Save both words", snapshot);
        assertThat(response.outcome()).isEqualTo(AgentOutcome.AWAITING_APPROVAL);
        assertThat(response.pendingAnalysisId()).isEqualTo("pending-text-1");
        assertThat(response.message()).contains("gut", "essen", "pending-text-1");
    }

    @Test
    void givenParagraphRequestForSavedWordsAndGrammar_whenProcessing_thenRetrievesBothBeforeAnswering() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("find_vocabulary", """
                        {"wordTypeName":null,"analysisId":null,"lessonNumber":null,
                         "startDate":null,"endDate":null,"timezone":null,"maximumResults":null}
                        """),
                toolCall("find_grammar", """
                        {"analysisId":null,"lessonNumber":null}
                        """),
                message("Ich esse gut. Saved grammar: adjectives agree with nouns."));
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        when(knowledge.findVocabulary(1, null, null, null, null, null, null, null))
                .thenReturn(List.of(vocabularyResult(1L, "essen")));
        when(knowledge.findGrammar(1, null, null)).thenReturn(List.of(
                new com.fkhr.languagemate.knowledge.model.Grammar(
                        2L, 1, null, "Adjective agreement", "adjective agreement",
                        "Adjectives agree with nouns.", null, null)));
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest(
                "Write a paragraph using my saved vocabulary and grammar."));

        verify(knowledge).findVocabulary(1, null, null, null, null, null, null, null);
        verify(knowledge).findGrammar(1, null, null);
        ArgumentCaptor<Prompt> prompts = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, times(3)).call(prompts.capture());
        assertThat(prompts.getAllValues().get(2).toString())
                .contains("essen", "Adjective agreement", "Adjectives agree with nouns.");
        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).contains("Ich esse gut");
    }

    @Test
    void givenFewerSavedWordsThanRequested_whenGeneratingParagraph_thenReportsTheShortfall() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(2, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("find_vocabulary", """
                        {"wordTypeName":null,"analysisId":null,"lessonNumber":null,"startDate":null,"endDate":null,"timezone":null,"maximumResults":3}
                        """),
                message("Only one saved word matched, so this paragraph uses one of the requested three words."));
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        when(knowledge.findVocabulary(2, null, null, null, null, null, null, 3))
                .thenReturn(List.of(vocabularyResult(7L, "die Reise")));
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest("Write a paragraph using 3 saved travel words."));

        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).contains("Only one saved word matched");
        verify(knowledge).findVocabulary(2, null, null, null, null, null, null, 3);
    }

    @Test
    void givenExerciseRequest_whenProcessing_thenGeneratesTransientExercisesWithoutKnowledgeToolCalls() {
        AgentRequestService requestService = requestServiceFor(
                new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI));
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec responseSpec = mock(ChatClient.CallResponseSpec.class);
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user("Create a short German case exercise")).thenReturn(requestSpec);
        when(requestSpec.tools(any(Object[].class))).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(responseSpec);
        when(responseSpec.content()).thenReturn("Fill in the correct article: ___ Mann liest.");
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest("Create a short German case exercise"));

        ArgumentCaptor<String> systemPrompt = ArgumentCaptor.forClass(String.class);
        verify(requestSpec).system(systemPrompt.capture());
        assertThat(systemPrompt.getValue()).contains("only in the current response", "Do not save them");
        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).contains("Fill in the correct article");
        verifyNoInteractions(knowledge);
    }

    @Test
    void givenRelevantSavedGrammar_whenAskedForExplanation_thenUsesSavedContextAndAddsExamples() {
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        CapturingRequestService requestService = requestServiceFor(snapshot);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        when(chatModel.getOptions()).thenReturn(GoogleGenAiChatOptions.builder().build());
        when(provider.clientFor(SettingsManagement.ChatProvider.GEMINI)).thenReturn(chatClient);
        when(chatModel.call(any(Prompt.class))).thenReturn(
                toolCall("search_grammar", """
                        {"query":"word order in German subordinate clauses","analysisId":null,
                         "lessonNumber":null,"limit":5}
                        """),
                message("The saved rule places the conjugated verb at the end. Example: ..., weil ich heute lerne."));
        KnowledgeApplicationService knowledge = mock(KnowledgeApplicationService.class);
        when(knowledge.searchGrammar(1, "word order in German subordinate clauses", null, null, 5))
                .thenReturn(List.of(new Grammar(4L, 1, 12L, "Subordinate clause word order",
                        "subordinate clause word order", "The conjugated verb comes last.", null, null)));
        LanguageMateAgent agent = new LanguageMateAgent(provider,
                mock(DocumentAnalysisApplicationService.class), knowledge, requestService);

        AgentResponse response = agent.process(new AgentRequest(
                "Explain German subordinate clause word order with an example."));

        ArgumentCaptor<Prompt> prompts = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, times(2)).call(prompts.capture());
        assertThat(prompts.getAllValues().get(1).toString())
                .contains("Subordinate clause word order", "The conjugated verb comes last.");
        assertThat(response.outcome()).isEqualTo(AgentOutcome.COMPLETED);
        assertThat(response.message()).contains("saved rule", "weil ich heute lerne");
        verify(knowledge).searchGrammar(1, "word order in German subordinate clauses", null, null, 5);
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
                .thenThrow(new IllegalStateException("secret configuration explanation"));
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

    private Vocabulary vocabulary(long id, String word) {
        return new Vocabulary(id, 1, 1L, null, word, word.toLowerCase(), null, null,
                List.of("translation"), List.of(), null, null);
    }

    private VocabularyResult vocabularyResult(long id, String word) {
        return new VocabularyResult(id, "NOUN", word, null, null, List.of("translation"), List.of(), null);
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
