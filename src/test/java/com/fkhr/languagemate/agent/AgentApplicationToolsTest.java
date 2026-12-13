package com.fkhr.languagemate.agent;

import com.fkhr.languagemate.application.service.DocumentAnalysisApplicationService;
import com.fkhr.languagemate.application.service.DocumentAnalysisPreparationResult;
import com.fkhr.languagemate.application.service.DocumentAnalysisRequest;
import com.fkhr.languagemate.application.service.KnowledgeApplicationService;
import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;
import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.semantic.DocumentContentRetrievalException;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import org.junit.jupiter.api.Test;
import org.springframework.ai.support.ToolCallbacks;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AgentApplicationToolsTest {

    @Test
    void givenPageRangeAnalysisToolCall_whenInvoked_thenDelegatesWithRequestSnapshotAndRecordsOutcome() {
        DocumentAnalysisApplicationService documentService = mock(DocumentAnalysisApplicationService.class);
        KnowledgeApplicationService knowledgeService = mock(KnowledgeApplicationService.class);
        AgentRequestService requestService = mock(AgentRequestService.class);
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(2, SettingsManagement.ChatProvider.GROQ);
        String explanation = "Focus on interview vocabulary and explain these terms.";
        AgentRequestContext context = new AgentRequestContext("Analyse pages two to four", snapshot);
        DocumentAnalysisPreparationResult preparationResult =
                DocumentAnalysisPreparationResult.needsClarification("Confirm the requested scope.");
        AgentResponse clarification = AgentResponse.needsClarification("Confirm the requested scope.");
        when(documentService.prepare(any(DocumentAnalysisRequest.class), eq(snapshot))).thenReturn(preparationResult);
        when(requestService.fromDocumentAnalysis(preparationResult)).thenReturn(clarification);
        AtomicReference<AgentResponse> outcome = new AtomicReference<>();
        AgentApplicationTools tools = new AgentApplicationTools(
                documentService, knowledgeService, context, requestService, outcome);

        DocumentAnalysisPreparationResult result = tools.prepareDocumentAnalysis(
                "Book.pdf", "PAGE_RANGE", 2, 4, null, explanation, false);

        assertThat(result).isSameAs(preparationResult);
        assertThat(outcome.get()).isSameAs(clarification);
        verify(documentService).prepare(
                new DocumentAnalysisRequest("Book.pdf", DocumentScopeRequest.pageRange(2, 4), explanation, false), snapshot);
        verifyNoInteractions(knowledgeService);
    }

    @Test
    void givenInvalidScopeArguments_whenPreparing_thenDelegatesClarificationRequestWithoutBroadeningScope() {
        DocumentAnalysisApplicationService documentService = mock(DocumentAnalysisApplicationService.class);
        KnowledgeApplicationService knowledgeService = mock(KnowledgeApplicationService.class);
        AgentRequestService requestService = mock(AgentRequestService.class);
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        AgentRequestContext context = new AgentRequestContext("Analyse the selected pages", snapshot);
        DocumentAnalysisPreparationResult clarification =
                DocumentAnalysisPreparationResult.needsClarification("Please specify a valid scope.");
        when(documentService.prepare(any(DocumentAnalysisRequest.class), eq(snapshot))).thenReturn(clarification);
        AtomicReference<AgentResponse> outcome = new AtomicReference<>();
        AgentApplicationTools tools = new AgentApplicationTools(
                documentService, knowledgeService, context, requestService, outcome);

        tools.prepareDocumentAnalysis("Book.pdf", "PAGE_RANGE", null, null, null, "", false);

        verify(documentService).prepare(
                new DocumentAnalysisRequest("Book.pdf", null, "", false), snapshot);
    }

    @Test
    void givenOmittedExplanation_whenPreparing_thenPassesEmptyExplanationToApplicationService() {
        DocumentAnalysisApplicationService documentService = mock(DocumentAnalysisApplicationService.class);
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        AgentApplicationTools tools = new AgentApplicationTools(documentService,
                mock(KnowledgeApplicationService.class), new AgentRequestContext("Analyze this book", snapshot),
                mock(AgentRequestService.class), new AtomicReference<>());
        when(documentService.prepare(any(DocumentAnalysisRequest.class), eq(snapshot))).thenReturn(
                DocumentAnalysisPreparationResult.needsClarification("Clarify scope."));

        tools.prepareDocumentAnalysis("Book.pdf", "WHOLE_DOCUMENT", null, null, null, null, false);

        verify(documentService).prepare(new DocumentAnalysisRequest("Book.pdf",
                DocumentScopeRequest.wholeDocument(), "", false), snapshot);
    }

    @Test
    void givenConflictingWholeDocumentArguments_whenPreparing_thenDoesNotDropPageFilter() {
        DocumentAnalysisApplicationService documentService = mock(DocumentAnalysisApplicationService.class);
        KnowledgeApplicationService knowledgeService = mock(KnowledgeApplicationService.class);
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        AgentRequestContext context = new AgentRequestContext("Analyse the whole book", snapshot);
        when(documentService.prepare(any(DocumentAnalysisRequest.class), eq(snapshot))).thenReturn(
                DocumentAnalysisPreparationResult.needsClarification("Please clarify the scope."));
        AgentApplicationTools tools = new AgentApplicationTools(documentService, knowledgeService,
                context, mock(AgentRequestService.class), new AtomicReference<>());

        tools.prepareDocumentAnalysis("Book.pdf", "WHOLE_DOCUMENT", 2, 4, null, "", false);

        verify(documentService).prepare(new DocumentAnalysisRequest("Book.pdf", null, "", false), snapshot);
    }

    @Test
    void givenVocabularyToolCall_whenInvoked_thenUsesRequestLanguageAndDelegatesToApplicationService() {
        DocumentAnalysisApplicationService documentService = mock(DocumentAnalysisApplicationService.class);
        KnowledgeApplicationService knowledgeService = mock(KnowledgeApplicationService.class);
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(2, SettingsManagement.ChatProvider.GROQ);
        AgentApplicationTools tools = new AgentApplicationTools(
                documentService, knowledgeService,
                new AgentRequestContext("Find verbs", snapshot), mock(AgentRequestService.class),
                new AtomicReference<>());
        when(knowledgeService.findVocabulary(2, "VERB", 9L, 3, null, null, "Asia/Yerevan", 4)).thenReturn(List.of());

        assertThat(tools.findVocabulary("VERB", 9L, 3, null, null, "Asia/Yerevan", 4)).isEmpty();

        verify(knowledgeService).findVocabulary(2, "VERB", 9L, 3, null, null, "Asia/Yerevan", 4);
        verifyNoInteractions(documentService);
    }

    @Test
    void givenKnowledgeGenerationTools_whenReadingTheirDefinitions_thenGuidesExactAndSemanticRetrieval() {
        AgentApplicationTools tools = new AgentApplicationTools(
                mock(DocumentAnalysisApplicationService.class), mock(KnowledgeApplicationService.class),
                new AgentRequestContext("generate learning material",
                        new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI)),
                mock(AgentRequestService.class), new AtomicReference<>());
        var toolDescriptions = java.util.Arrays.stream(ToolCallbacks.from(tools))
                .collect(java.util.stream.Collectors.toMap(
                        callback -> callback.getToolDefinition().name(),
                        callback -> callback.getToolDefinition().description()));

        assertThat(toolDescriptions.get("find_vocabulary")).contains(
                "wordType as the singular canonical type name",
                "ISO YYYY-MM-DD form",
                "pass that ISO date in both startDate and endDate",
                "inclusive first and last dates",
                "leave it unset for all matching entries",
                "valid IANA zone",
                "Limited results are recent-first",
                "ask for the year",
                "generate Präteritum and Perfekt",
                "generated, not stored data");
        assertThat(toolDescriptions.get("search_vocabulary")).contains(
                "semantic search only when selecting saved vocabulary by meaning rather than exact");
        assertThat(toolDescriptions.get("find_grammar")).contains(
                "Use returned records as saved grammar context",
                "do not imply a generated explanation came from saved grammar");
        assertThat(toolDescriptions.get("search_grammar")).contains(
                "Use this for meaning-based or named-rule explanations",
                "label any explanation and examples as general knowledge");
    }

    @Test
    void givenLessonAnalysisToolCall_whenInvoked_thenUsesNumericLessonNumbers() {
        DocumentAnalysisApplicationService documentService = mock(DocumentAnalysisApplicationService.class);
        KnowledgeApplicationService knowledgeService = mock(KnowledgeApplicationService.class);
        AgentRequestService requestService = mock(AgentRequestService.class);
        RuntimeSettingsSnapshot snapshot = new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI);
        DocumentAnalysisPreparationResult result =
                DocumentAnalysisPreparationResult.needsClarification("Missing lesson content.");
        when(documentService.prepare(any(DocumentAnalysisRequest.class), eq(snapshot))).thenReturn(result);
        when(requestService.fromDocumentAnalysis(result)).thenReturn(
                AgentResponse.needsClarification("Missing lesson content."));
        AgentApplicationTools tools = new AgentApplicationTools(documentService, knowledgeService,
                new AgentRequestContext("Analyse lessons", snapshot), requestService, new AtomicReference<>());

        tools.prepareDocumentAnalysis("Book.pdf", "LESSONS", null, null, List.of(3, 4), "", true);

        verify(documentService).prepare(new DocumentAnalysisRequest(
                "Book.pdf", DocumentScopeRequest.lessons(Set.of(3, 4)), "", true), snapshot);
    }

    @Test
    void givenToolInstance_whenRegistering_thenExposesOnlyTheDocumentAndKnowledgeUseCases() {
        AgentApplicationTools tools = new AgentApplicationTools(
                mock(DocumentAnalysisApplicationService.class), mock(KnowledgeApplicationService.class),
                new AgentRequestContext("search", new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI)),
                mock(AgentRequestService.class), new AtomicReference<>());

        assertThat(ToolCallbacks.from(tools))
                .extracting(callback -> callback.getToolDefinition().name())
                .containsExactlyInAnyOrder("prepare_document_analysis", "prepare_knowledge", "find_vocabulary", "find_grammar",
                        "search_vocabulary", "search_grammar", "search_document_content");
    }

    @Test
    void givenDocumentContentTool_whenReadingItsDefinition_thenContainsTextbookSpecificGuidance() {
        AgentApplicationTools tools = new AgentApplicationTools(
                mock(DocumentAnalysisApplicationService.class), mock(KnowledgeApplicationService.class),
                new AgentRequestContext("search", new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI)),
                mock(AgentRequestService.class), new AtomicReference<>());

        String description = java.util.Arrays.stream(ToolCallbacks.from(tools))
                .filter(callback -> callback.getToolDefinition().name().equals("search_document_content"))
                .findFirst()
                .orElseThrow()
                .getToolDefinition()
                .description();

        assertThat(description).contains(
                "Use this tool before answering questions about textbook content",
                "Ground textbook claims only in returned chunks",
                "If no chunks match",
                "If retrieval fails",
                "clearly label textbook-supported information separately",
                "must not attribute general knowledge to the textbook");
    }

    @Test
    void givenDocumentSearchToolCall_whenInvoked_thenDelegatesQueryAndScopeFilters() {
        DocumentAnalysisApplicationService documentService = mock(DocumentAnalysisApplicationService.class);
        KnowledgeApplicationService knowledgeService = mock(KnowledgeApplicationService.class);
        List<Integer> lessons = List.of(2, 3);
        List<DocumentChunk> expected = List.of(new DocumentChunk(
                8L, 5L, "passage", new float[0], "test", 0, 4, lessons, null));
        when(knowledgeService.searchDocumentChunks("past tense", 9L, 5L, 4, lessons, 6)).thenReturn(expected);
        AgentApplicationTools tools = new AgentApplicationTools(documentService, knowledgeService,
                new AgentRequestContext("Find this in the book", new RuntimeSettingsSnapshot(
                        1, SettingsManagement.ChatProvider.GEMINI)),
                mock(AgentRequestService.class), new AtomicReference<>());

        assertThat(tools.searchDocumentContent("past tense", 9L, 5L, 4, lessons, 6)).isSameAs(expected);

        verify(knowledgeService).searchDocumentChunks("past tense", 9L, 5L, 4, lessons, 6);
        verifyNoInteractions(documentService);
    }

    @Test
    void givenDocumentRetrievalFailure_whenSearchToolIsInvoked_thenRecordsFailedOutcome() {
        DocumentAnalysisApplicationService documentService = mock(DocumentAnalysisApplicationService.class);
        KnowledgeApplicationService knowledgeService = mock(KnowledgeApplicationService.class);
        AgentRequestService requestService = mock(AgentRequestService.class);
        DocumentContentRetrievalException failure = new DocumentContentRetrievalException(
                new IllegalStateException("database unavailable"));
        AgentResponse failedResponse = AgentResponse.failed("Textbook content retrieval failed. Please try again.");
        when(knowledgeService.searchDocumentChunks("past tense", null, null, null, null, 5)).thenThrow(failure);
        when(requestService.failed(failure)).thenReturn(failedResponse);
        AtomicReference<AgentResponse> outcome = new AtomicReference<>();
        AgentApplicationTools tools = new AgentApplicationTools(documentService, knowledgeService,
                new AgentRequestContext("Find this in the book", new RuntimeSettingsSnapshot(
                        1, SettingsManagement.ChatProvider.GEMINI)), requestService, outcome);

        org.junit.jupiter.api.Assertions.assertThrows(DocumentContentRetrievalException.class,
                () -> tools.searchDocumentContent("past tense", null, null, null, null, 5));

        assertThat(outcome.get()).isSameAs(failedResponse);
        verify(requestService).failed(failure);
    }
}
