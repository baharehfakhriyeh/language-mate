# Phase 13 — RAG and Learning Workflows

## Objective

Implement the language-learning workflows that use stored knowledge and document content: semantic textbook retrieval, grounded and general answers, combined answers, and generated learning material.

## Dependency shape

```text
13.1 Document content retrieval
             │
             ▼
13.2 Textbook-grounded answers ──► 13.3 Combined textbook and general answers

13.4 Saved-knowledge learning generation
             │
             └── can proceed independently of 13.1
```

General language questions can be implemented as part of 13.3's shared agent workflow. All tasks use the active language from the request snapshot.

## Dependencies on previous phases

- Phase 5: vocabulary and grammar management.
- Phase 6: semantic retrieval and vector search foundations.
- Phase 10: persisted document chunks and metadata.
- Phase 11: AI Agent and Spring AI tool-calling cycle.
- Phase 12: MCP request path through `process_request`.

## Tasks

### Task 13.1 — Retrieve document content semantically

**Purpose and expected outcome:** Make stored textbook chunks available to agent workflows through the application boundary, including supported document and lesson/page scope filters.

**Subtasks:**

1. Add document-chunk semantic retrieval to Semantic Knowledge Retrieval, reusing its repository and Gemini embedding integration.
2. Expose a read-only application use case and agent tool accepting a query and applicable scope filters.
3. Return chunk content and available source metadata for attribution.
4. Distinguish no matching chunks from invalid filters and retrieval failures.

**Dependencies:** Prior phases 6, 10, 11, and 12; no dependency on another Phase 13 task.

**Expected files/components:** `SemanticKnowledgeRetrieval`; existing `DocumentChunkSemanticSearchRepository` and adapter; `KnowledgeApplicationService` or appropriate existing application service; `AgentApplicationTools`; focused semantic, application, and agent tests.

**Acceptance criteria:**

- Queries retrieve semantically similar chunks using Gemini embeddings.
- Document, analysis, page, and lesson filters are applied without broadening requested scope.
- Results include available metadata for source attribution.
- Empty results and retrieval errors are distinguishable to callers.
- The agent tool delegates through Application Services and does not access repositories.

**Recommended tests:** Semantic retrieval unit tests; adapter integration tests for filters; application and agent tool tests for metadata, empty results, and errors.

**Complexity:** Medium

**Status:** Completed

### Task 13.2 — Answer textbook questions with grounded RAG

**Purpose and expected outcome:** Answer textbook-specific questions using retrieved chunks, avoiding unsupported claims about textbook content.

**Subtasks:**

1. Have the agent retrieve relevant chunks before answering textbook-specific questions.
2. Pass retrieved content and source metadata as request-scoped context.
3. Report missing supporting material and retrieval failures accurately.
4. Include available source references in answers.

**Dependencies:** Task 13.1; prior Phases 11 and 12.

**Expected files/components:** `LanguageMateAgent`, request-scoped agent tools/context, `AgentRequestService` if needed for outcome reporting; agent workflow tests.

**Acceptance criteria:**

- Textbook questions trigger retrieval before answer generation.
- Responses are grounded in returned content and identify available source references.
- The agent does not invent textbook details when evidence is missing.
- No-match and retrieval-failure cases are communicated accurately.

**Recommended tests:** Agent tests for supporting chunks, no matches, and retrieval failure; verify retrieved content and metadata reach answer generation.

**Complexity:** Medium

**Status:** Completed

### Task 13.3 — Support general and combined language answers

**Purpose and expected outcome:** Answer general language questions and questions combining textbook information with broader explanations or examples, clearly separating their sources.

**Subtasks:**

1. Support general language questions in the request's active learning language.
2. For combined requests, retrieve textbook context and label textbook-derived information separately from general explanations/examples.
3. Use the immutable request language and provider snapshot throughout the request.

**Dependencies:** Prior Phases 11 and 12; Task 13.1 for combined textbook answers. General questions can be implemented independently of 13.1.

**Expected files/components:** `LanguageMateAgent`, agent request context/tools as needed; agent tests. Workflows remain available through `process_request`; no new MCP tool is expected.

**Acceptance criteria:**

- General questions receive useful answers in the active learning language.
- Combined answers distinguish retrieved textbook content from general knowledge.
- Provider and language settings come from the request snapshot for the full request.
- Missing textbook evidence is not attributed to the textbook.

**Recommended tests:** Agent tests for general German and English requests, combined sourced answers, and combined answers without retrieved support.

**Complexity:** Medium

**Status:** Completed

### Task 13.4 — Generate learning material from saved knowledge

**Purpose and expected outcome:** Generate paragraphs using saved vocabulary, exercises on request, and grammar explanations with examples, in the active language and using relevant saved knowledge.

**Subtasks:**

1. Add application-backed agent operations to retrieve vocabulary using exact lesson, analysis, and count filters when specified; reuse relational retrieval for exact filters and semantic search only for meaning-based selection.
2. Generate paragraphs using selected saved vocabulary and ensure requested words are represented.
3. Generate exercises and grammar explanations with examples in the active language, using saved grammar context when relevant.
4. Keep generated exercises transient; do not persist exercises, answers, or performance history.

**Dependencies:** Prior Phases 5, 6, 11, and 12; independent of Tasks 13.1–13.3.

**Expected files/components:** `KnowledgeApplicationService`, `AgentApplicationTools`, `LanguageMateAgent`; focused application and agent tests.

**Acceptance criteria:**

- Paragraphs use saved vocabulary matching requested lesson/analysis filters and requested count when supplied.
- Exercises can be generated on request without persistence.
- Grammar explanations include relevant examples and use the active language.
- Missing saved vocabulary/grammar is not represented as retrieved knowledge.
- Any requested knowledge modification continues to follow existing approval requirements; this task covers retrieval and generation.

**Recommended tests:** Application and agent tests for lesson-filtered selection, insufficient matching vocabulary, transient exercise generation, and grammar context/examples.

**Complexity:** Medium

**Status:** Completed

## Cross-task acceptance criteria

- RAG and generation remain request-scoped; conversation history and exercise/performance data are not persisted.
- Existing repository interfaces and adapters are reused; no new architectural component or retrieval framework is introduced.
- Workflow tests cover key success, no-result, and failure behavior within each task.

## Participation and learning

User review and hands-on prompt/context experiments are especially valuable in Tasks 13.2–13.4 for grounded textbook answers, source separation, and vocabulary-based generation. Keep workflow behavior instructions in the agent, not AI Provider Integration.

## Out of scope

- Exercise history and performance tracking.
- Conversation history or persistent request-response records.
- New external MCP tools for these agent-driven workflows.
- Additional agents, generic workflow engines, or custom retrieval frameworks.

## Phase completion notes

- All four Phase 13 tasks were implemented and accepted by the user. The WBS acceptance criteria are complete.
- Task 13.1 verification: 17 focused tests passed. A full `mvn package` run reported 210 tests, 0 failures, 7 errors, and 9 skipped. Six Google Drive integration tests could not initialize their token store outside the workspace, and the MCP server integration test could not open a loopback socket in the sandbox. `mvn -DskipTests package` succeeded.
- Task 13.2 verification: 30 focused tests passed; `mvn -DskipTests package` succeeded.
- Task 13.3 verification: 18 focused tests passed; `mvn -DskipTests package` succeeded. A later prompt-scoping adjustment also passed 16 focused agent/tool tests and the package build.
- Task 13.4 verification: 28 focused tests passed; `mvn -DskipTests package` succeeded.
- Source references in RAG answers are limited to metadata exposed by the existing document-chunk model (analysis, page, lesson, and chunk details); document name and ID are not included in that model.
- Exact lesson filters are supported for saved-vocabulary generation. Requests such as “my last lesson” must be clarified because the current tools cannot resolve that phrase to a lesson number or analysis ID without broadening the search.
- Future follow-up, explicitly deferred by the user: analyze arbitrary user-pasted text, prepare new vocabulary candidates, show them for approval, and save them after approval. This workflow is not part of the approved Phase 13 task breakdown and is not implemented.
- Phase 13 is complete. Phase 14 has not been started.
