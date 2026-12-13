package com.fkhr.languagemate.agent;

import com.fkhr.languagemate.application.service.DocumentAnalysisApplicationService;
import com.fkhr.languagemate.application.service.DocumentAnalysisPreparationResult;
import com.fkhr.languagemate.application.service.DocumentAnalysisRequest;
import com.fkhr.languagemate.application.service.KnowledgeApplicationService;
import com.fkhr.languagemate.application.service.VocabularyResult;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import com.fkhr.languagemate.semantic.DocumentContentRetrievalException;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/** Per-request Spring AI tools that delegate to application services. */
public class AgentApplicationTools {

    private final DocumentAnalysisApplicationService documentAnalysisService;
    private final KnowledgeApplicationService knowledgeService;
    private final AgentRequestContext requestContext;
    private final AgentRequestService requestService;
    private final AtomicReference<AgentResponse> workflowOutcome;

    public AgentApplicationTools(
            DocumentAnalysisApplicationService documentAnalysisService,
            KnowledgeApplicationService knowledgeService,
            AgentRequestContext requestContext,
            AgentRequestService requestService,
            AtomicReference<AgentResponse> workflowOutcome) {
        this.documentAnalysisService = Objects.requireNonNull(documentAnalysisService);
        this.knowledgeService = Objects.requireNonNull(knowledgeService);
        this.requestContext = Objects.requireNonNull(requestContext);
        this.requestService = Objects.requireNonNull(requestService);
        this.workflowOutcome = Objects.requireNonNull(workflowOutcome);
    }

    @Tool(
            name = "prepare_document_analysis",
            description = "Prepare vocabulary and grammar analysis for a named Google Drive document and explicit "
                    + "scope. Use the exact scope requested. Set confirmRepeat only after the user confirms a repeated "
                    + "analysis. The result is pending approval and has not been saved.")
    public DocumentAnalysisPreparationResult prepareDocumentAnalysis(
            @ToolParam(description = "Exact Google Drive document name.") String fileName,
            @ToolParam(description = "Requested scope type: WHOLE_DOCUMENT, PAGE_RANGE, or LESSONS.") String scopeType,
            @ToolParam(description = "First page for PAGE_RANGE; omit for other scopes.", required = false) Integer pageStart,
            @ToolParam(description = "Last page for PAGE_RANGE; omit for other scopes.", required = false) Integer pageEnd,
            @ToolParam(description = "Numeric lesson numbers for LESSONS; omit for other scopes.", required = false)
                    List<Integer> lessonNumbers,
            @ToolParam(description = "Explanation and details that user gives in the prompt.", required = false) String explanation,
            @ToolParam(description = "True only after the user confirms repeating an existing file and scope.",
                    required = false) Boolean confirmRepeat) {
        DocumentAnalysisRequest request = new DocumentAnalysisRequest(
                fileName, toScope(scopeType, pageStart, pageEnd, lessonNumbers), explanation, Boolean.TRUE.equals(confirmRepeat));
        DocumentAnalysisPreparationResult result = documentAnalysisService.prepare(
                request, requestContext.settings());
        workflowOutcome.set(requestService.fromDocumentAnalysis(result));
        return result;
    }

    @Tool(name = "prepare_knowledge", description = "Analyse user-provided text or a word list and prepare new vocabulary and grammar for review. "
            + "Nothing is saved before approval. For ambiguous words, return each applicable word type as a separate candidate.")
    public DocumentAnalysisPreparationResult prepareKnowledge(
            @ToolParam(description = "Paragraph or manually supplied word list to analyse.") String text,
            @ToolParam(description = "Optional focus or instructions for the analysis.", required = false) String explanation) {
        DocumentAnalysisPreparationResult result = documentAnalysisService.prepareKnowledge(
                text, explanation, requestContext.settings());
        workflowOutcome.set(requestService.fromDocumentAnalysis(result));
        return result;
    }

    @Tool(
            name = "find_vocabulary",
            description = "Retrieve saved vocabulary in the request's active learning language. Use wordType as the singular canonical type name "
                    + "(VERB, NOUN, ADJECTIVE, ADVERB, or EXPRESSION); interpret phrases like 'German verbs' as VERB and keep language from the active setting. "
                    + "date bounds in ISO YYYY-MM-DD form (interpret numeric user dates as day/month/year), and pass the client's "
                    + "timezone when available; omit it otherwise, which defaults to UTC. Timezone must be a valid IANA zone. "
                    + "For one requested date, pass that ISO date in both startDate and endDate. For a date range, pass its "
                    + "inclusive first and last dates in startDate and endDate. Leave both dates unset when no date is requested. "
                    + "Set maximumResults only when the user asks for a count; leave it unset for all matching entries. "
                    + "Limited results are recent-first and include readable word-type names. "
                    + "If the user gives a month without a year and context does not establish it, ask for the year. "
                    + "Do not invent saved records. For requested German verb past forms, generate Präteritum and Perfekt "
                    + "with the auxiliary from returned saved verbs and identify them as generated, not stored data.")
    public List<VocabularyResult> findVocabulary(
            @ToolParam(description = "Optional word type name, such as VERB or ADJECTIVE.", required = false) String wordTypeName,
            @ToolParam(description = "Optional document analysis ID filter.", required = false) Long analysisId,
            @ToolParam(description = "Optional numeric lesson filter.", required = false) Integer lessonNumber,
            @ToolParam(description = "Optional inclusive start date in ISO YYYY-MM-DD form.", required = false) String startDate,
            @ToolParam(description = "Optional inclusive end date in ISO YYYY-MM-DD form.", required = false) String endDate,
            @ToolParam(description = "Optional IANA timezone, for example Asia/Yerevan; defaults to UTC.", required = false) String timezone,
            @ToolParam(description = "Maximum number of saved vocabulary records to return.", required = false)
                    Integer maximumResults) {
        return knowledgeService.findVocabulary(
                requestContext.settings().activeLanguageId(), wordTypeName, analysisId, lessonNumber,
                startDate, endDate, timezone, maximumResults);
    }

    @Tool(
            name = "find_grammar",
            description = "Find saved grammar explanations using exact document analysis and lesson filters in the "
                    + "request's active learning language. Use returned records as saved grammar context; if none "
                    + "match, do not imply a generated explanation came from saved grammar.")
    public List<Grammar> findGrammar(
            @ToolParam(description = "Optional document analysis ID filter.", required = false) Long analysisId,
            @ToolParam(description = "Optional numeric lesson filter.", required = false) Integer lessonNumber) {
        return knowledgeService.findGrammar(
                requestContext.settings().activeLanguageId(), analysisId, lessonNumber);
    }

    @Tool(
            name = "search_vocabulary",
            description = "Use semantic search only when selecting saved vocabulary by meaning rather than exact "
                    + "lesson, analysis, word type, or count. Search by a non-empty query, optionally filtered by "
                    + "word type, analysis, and lesson. When generating a paragraph from results, include every "
                    + "selected word in its exact stored form at least once and do not claim missing vocabulary was used.")
    public List<Vocabulary> searchVocabulary(
            @ToolParam(description = "A concise semantic search query.") String query,
            @ToolParam(description = "Optional word type ID filter.", required = false) Long wordTypeId,
            @ToolParam(description = "Optional document analysis ID filter.", required = false) Long analysisId,
            @ToolParam(description = "Optional numeric lesson filter.", required = false) Integer lessonNumber,
            @ToolParam(description = "Maximum number of matches.") int limit) {
        return knowledgeService.searchVocabulary(requestContext.settings().activeLanguageId(),
                query, wordTypeId, analysisId, lessonNumber, limit);
    }

    @Tool(
            name = "search_grammar",
            description = "Use this for meaning-based or named-rule explanations when saved grammar may be relevant. "
                    + "Search by meaning, optionally filtered by analysis and lesson, and use returned records as saved "
                    + "grammar context. If no saved rule matches, label any explanation and examples as general "
                    + "knowledge; do not present them as retrieved or saved.")
    public List<Grammar> searchGrammar(
            @ToolParam(description = "A concise semantic search query.") String query,
            @ToolParam(description = "Optional document analysis ID filter.", required = false) Long analysisId,
            @ToolParam(description = "Optional numeric lesson filter.", required = false) Integer lessonNumber,
            @ToolParam(description = "Maximum number of matches.") int limit) {
        return knowledgeService.searchGrammar(requestContext.settings().activeLanguageId(),
                query, analysisId, lessonNumber, limit);
    }

    @Tool(
            name = "search_document_content",
            description = "Use this tool before answering questions about textbook content. Search saved textbook "
                    + "content by semantic similarity and apply any requested document, analysis, page, or numeric "
                    + "lesson filters exactly; do not broaden the requested scope. Ground textbook claims only in "
                    + "returned chunks and cite available page and lesson locations, or analysis and chunk references "
                    + "when those are unavailable. If no chunks match, say no relevant saved textbook content was "
                    + "found and that you cannot confirm what the textbook says; do not guess. If retrieval fails, "
                    + "report that retrieval failed, not that no matches were found. Results include analysis, page, "
                    + "lesson, and chunk metadata when available. For requests that also ask for general-language "
                    + "explanations or examples, clearly label textbook-supported information separately from "
                    + "additional general knowledge. If no chunks match, you may still answer the general part, but "
                    + "must say that the textbook content could not be confirmed and must not attribute general "
                    + "knowledge to the textbook.")
    public List<DocumentChunk> searchDocumentContent(
            @ToolParam(description = "A concise semantic search query about the textbook content.") String query,
            @ToolParam(description = "Optional document ID filter.", required = false) Long documentId,
            @ToolParam(description = "Optional document analysis ID filter.", required = false) Long analysisId,
            @ToolParam(description = "Optional page number filter.", required = false) Integer pageNumber,
            @ToolParam(description = "Optional numeric lesson number filters.", required = false)
                    List<Integer> lessonNumbers,
            @ToolParam(description = "Maximum number of matching chunks.") int limit) {
        try {
            return knowledgeService.searchDocumentChunks(
                    query, documentId, analysisId, pageNumber, lessonNumbers, limit);
        } catch (DocumentContentRetrievalException retrievalFailure) {
            workflowOutcome.set(requestService.failed(retrievalFailure));
            throw retrievalFailure;
        }
    }

    private DocumentScopeRequest toScope(
            String scopeType, Integer pageStart, Integer pageEnd, List<Integer> lessonNumbers) {
        if (scopeType == null) {
            return null;
        }
        return switch (scopeType.trim().toUpperCase(Locale.ROOT)) {
            case "WHOLE_DOCUMENT" -> pageStart != null || pageEnd != null
                    || (lessonNumbers != null && !lessonNumbers.isEmpty())
                    ? null
                    : DocumentScopeRequest.wholeDocument();
            case "PAGE_RANGE" -> pageStart == null || pageEnd == null
                    || pageStart < 1 || pageEnd < pageStart
                    || (lessonNumbers != null && !lessonNumbers.isEmpty())
                    ? null
                    : DocumentScopeRequest.pageRange(pageStart, pageEnd);
            case "LESSONS" -> pageStart != null || pageEnd != null
                    || lessonNumbers == null || lessonNumbers.isEmpty()
                    || lessonNumbers.stream().anyMatch(number -> number == null || number < 1)
                    ? null
                    : DocumentScopeRequest.lessons(Set.copyOf(lessonNumbers));
            default -> null;
        };
    }
}
