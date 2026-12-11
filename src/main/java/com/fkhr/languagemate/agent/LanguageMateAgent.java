package com.fkhr.languagemate.agent;

import com.fkhr.languagemate.application.service.DocumentAnalysisApplicationService;
import com.fkhr.languagemate.application.service.KnowledgeApplicationService;
import com.fkhr.languagemate.integration.ai.AiChatClientProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/** Runs a single transient natural-language request through Spring AI's tool-calling cycle. */
@Service
public class LanguageMateAgent {

    private static final Logger LOGGER = LoggerFactory.getLogger(LanguageMateAgent.class);

    private static final String SYSTEM_PROMPT = """
            You are LanguageMate, a careful language-learning assistant.
            Use the registered tools for saved vocabulary, grammar, and document-analysis operations. For pasted text or word lists,
            use prepare_knowledge; for Google Drive files, use prepare_document_analysis.
            The active learning language for this request is %s.
            Respond in the active learning language unless the user explicitly requests another language, such as for a translation.
            Follow tool results exactly. If a tool asks for clarification, ask the user and do not guess,
            broaden the requested scope, or continue that workflow with invented values.
            If document analysis is awaiting approval, show the proposed vocabulary and grammar from the tool result,
            explain that nothing has been saved yet, include its pending analysis ID, and ask the user to approve or reject.
            Do not claim an operation or persistence succeeded unless the corresponding result confirms it.
            Do not invent saved records or document-analysis results. Do not perform document analysis yourself;
            the document-analysis workflow owns its analysis instructions.
            Generate requested exercises only in the current response. Do not save them or claim to retain exercise,
            answer, or performance history.
            Answer general language-learning questions directly when no application tool is needed.
            """;

    private final AiChatClientProvider chatClientProvider;
    private final DocumentAnalysisApplicationService documentAnalysisService;
    private final KnowledgeApplicationService knowledgeService;
    private final AgentRequestService requestService;

    public LanguageMateAgent(
            AiChatClientProvider chatClientProvider,
            DocumentAnalysisApplicationService documentAnalysisService,
            KnowledgeApplicationService knowledgeService,
            AgentRequestService requestService) {
        this.chatClientProvider = Objects.requireNonNull(chatClientProvider);
        this.documentAnalysisService = Objects.requireNonNull(documentAnalysisService);
        this.knowledgeService = Objects.requireNonNull(knowledgeService);
        this.requestService = Objects.requireNonNull(requestService);
    }

    public AgentResponse process(AgentRequest request) {
        AgentRequestContext context;
        try {
            context = requestService.begin(request);
        } catch (RuntimeException invalidRequest) {
            LOGGER.debug("Agent request initialization failed", invalidRequest);
            return requestService.failed(invalidRequest);
        }

        AtomicReference<AgentResponse> workflowOutcome = new AtomicReference<>();
        AgentApplicationTools tools = new AgentApplicationTools(
                documentAnalysisService, knowledgeService, context, requestService, workflowOutcome);
        try {
            ChatClient chatClient = chatClientProvider.clientFor(context.settings().activeChatProvider());
            String content = chatClient.prompt()
                    .system(SYSTEM_PROMPT.formatted(languageName(context.settings().activeLanguageId())))
                    .user(context.message())
                    .tools(tools)
                    .call()
                    .content();
            if (content == null || content.isBlank()) {
                AgentResponse toolOutcome = workflowOutcome.get();
                if (toolOutcome != null) {
                    return toolOutcome;
                }
                throw new IllegalStateException("The AI provider returned an empty response.");
            }

            AgentResponse toolOutcome = workflowOutcome.get();
            if (toolOutcome != null && toolOutcome.outcome() != AgentOutcome.COMPLETED) {
                if (toolOutcome.outcome() == AgentOutcome.FAILED) {
                    return toolOutcome;
                }
                return new AgentResponse(toolOutcome.outcome(), content, toolOutcome.pendingAnalysisId());
            }
            return requestService.completed(content);
        } catch (RuntimeException failure) {
            LOGGER.debug("Agent request processing failed", failure);
            AgentResponse toolOutcome = workflowOutcome.get();
            if (toolOutcome != null && toolOutcome.outcome() == AgentOutcome.FAILED) {
                return toolOutcome;
            }
            return requestService.failed(failure);
        }
    }

    private String languageName(int languageId) {
        return switch (languageId) {
            case 1 -> "German";
            case 2 -> "English";
            default -> throw new IllegalArgumentException("Unsupported learning language ID: " + languageId);
        };
    }
}
