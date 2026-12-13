# Phase 15 — Unified Knowledge Preparation and Flexible Vocabulary Retrieval

## Objective

Enable users to prepare vocabulary and grammar from pasted text or manually supplied words, review and approve the proposals, and retrieve saved vocabulary by word type, date, and recency. Preserve the existing Google Drive analysis workflow and support learning responses that use saved knowledge, including generated German past-tense forms when requested.

## Dependency shape

```text
15.1 Confirm workflow contracts and persistence design
                 │
        ┌────────┴────────┐
        ▼                 ▼
15.2 Text analysis,   15.3 Vocabulary retrieval,
     pending approval      date filters, and verb forms
        └────────┬────────┘
                 ▼
15.4 Natural-language workflow validation
```

Tasks 15.2 and 15.3 depend on 15.1 and can proceed independently. Task 15.4 consolidates their results.

## Dependencies on previous phases

- Phase 2: persistence, Flyway migrations, and database constraints.
- Phases 4–5: AI provider integration and vocabulary/grammar management.
- Phase 8: document text extraction, scope handling, and chunking patterns to reuse where suitable.
- Phases 9–10: structured document analysis, pending analysis state, approval/rejection, and atomic persistence.
- Phase 11: AI Agent and Spring AI tool-calling cycle.
- Phase 13: saved-knowledge retrieval and learning-material generation.
- Phase 14: integration and quality baseline.

## Tasks

### Task 15.1 — Confirm workflow contracts and persistence design

**Purpose and expected outcome:** Define how user-provided text joins the existing analysis and approval flow, and specify retrieval tool contracts before implementation.

**Subtasks:**

1. Review the current agent tools, application services, analysis workflow, pending-analysis model, approval persistence, knowledge-management components, and vocabulary repositories.
2. Define one internal `prepare_knowledge` tool contract for both pasted paragraphs and manually supplied word lists.
3. Define candidate output, duplicate handling, and ambiguity handling. When an input word has multiple available vocabulary types, prepare a separate candidate for each applicable type; detect duplicates by the existing language, normalized-word, and word-type uniqueness key.
4. Define how user-text analyses reuse the existing pending-analysis structure and approval/rejection lifecycle without introducing a separate pending model or generic workflow abstraction.
5. Define persistence for both sources: Drive analyses retain their `Document`; user-text analyses have no `Document` but persist `DocumentAnalysis`, chunks, and accepted knowledge after approval.
6. Confirm the schema and mapping changes needed for analyses without a document association, including preserving Drive document-deletion cascades and analysis-to-chunk cascades.
7. Define the `find_vocabulary` tool contract for word type, date/range, month/year, and recent-count filters.
8. Define the date contract: the agent converts user dates to ISO `YYYY-MM-DD` tool arguments; numeric dates use day/month/year interpretation; date-range endpoints are inclusive. Ask for a year when a month is given without enough context to establish it.
9. Confirm all preparation and retrieval use the active learning language captured for the request.

**Dependencies:** Phases 2, 5, 8–11, and 13–14; no dependency on another Phase 15 task.

**Expected files/components:** `AgentApplicationTools`, agent instructions, application services, `PendingAnalysisService`, analysis workflow and persistence, `DocumentAnalysis` model/entity/repository mapping, Flyway migration and database design documentation, vocabulary management/repository and retrieval adapter, and focused tests.

**Acceptance criteria:**

- One preparation workflow contract covers pasted paragraphs and manual word lists.
- The existing pending-analysis model and approval/rejection state transitions are reused.
- Drive analysis continues to require and persist its `Document`; user-text analysis does not create a `Document`.
- Both sources persist an analysis and its chunks only after approval; approved user-text analysis may have no document association.
- The schema and mappings allow a documentless analysis while retaining Drive document deletion cascading to its analyses and chunks.
- Tool contracts use word-type names and ISO date arguments, not database IDs or natural-language date strings.
- The active language is authoritative for each request.

**Recommended tests:** Existing pending-analysis, approval/persistence, document mapping, migration, chunk retrieval, vocabulary management, and agent tool tests as design references; add tests only for identified contract gaps during implementation tasks.

**Complexity:** Medium

**Status:** Completed

### Task 15.2 — Prepare knowledge from text and approve it atomically

**Purpose and expected outcome:** Let users submit arbitrary text or a manual word list, review proposed vocabulary and grammar, and approve or reject through the existing pending-analysis lifecycle.

**Subtasks:**

1. Implement application-service orchestration for user-provided text using the existing analysis workflow and active-language snapshot.
2. Prepare chunks when appropriate, particularly for longer text, and prepare candidate vocabulary, grammar, and embeddings without persisting them.
3. For ambiguous words, prepare candidates for all available types as separate rows. Exclude candidates already present for the same active language, normalized word, and type; report duplicates in the review result.
4. Register the prepared result in the existing in-memory pending-analysis structure. Do not create a Google Drive document or persist analysis, chunks, knowledge, or embeddings before approval.
5. Extend existing approval persistence so Drive approvals retain their current document/analysis/chunk behavior, while text approvals persist a documentless `DocumentAnalysis`, its chunks, and accepted vocabulary/grammar.
6. Keep all approval persistence in one transaction and preserve retryable pending state when persistence fails. Rejection removes the pending result without writing any records.
7. Expose preparation through one internal Spring AI `@Tool` method in `AgentApplicationTools`; route all business operations through Application Services.

**Dependencies:** Task 15.1; prior Phases 5, 9–11, and 14.

**Expected files/components:** New or extended knowledge-preparation workflow/application service, existing `PendingAnalysis` and `PendingAnalysisService`, `AnalysisApprovalService`, `ApprovedAnalysisPersistence`, `DocumentAnalysis` model/entity/adapter and migration, `DocumentManagement` only where needed, vocabulary/grammar management, `AgentApplicationTools`, agent instructions, and focused unit/integration tests.

**Acceptance criteria:**

- A pasted paragraph can prepare vocabulary and grammar; a comma-separated list such as `gut, essen` can prepare vocabulary without requiring grammar candidates.
- Ambiguous words produce separate candidates for each applicable available type; known entries are reported as duplicates per word/type key.
- The user reviews proposed candidates and receives the existing pending-analysis identifier before approval; no persistent records are created during preparation.
- Text approval persists a `DocumentAnalysis` with no `Document`, its associated chunks, and accepted vocabulary/grammar with the analysis association, atomically.
- Drive approval continues to create the `Document`, analysis, chunks, and accepted vocabulary/grammar as it does today.
- Rejection persists none of the pending analysis, chunks, vocabulary, grammar, or embeddings.
- A failed approval rolls back all writes and restores the pending item for retry; concurrent approval/rejection remains protected by existing state transitions.
- Internal tools delegate through Application Services and do not access repositories or business-management components directly.

**Recommended tests:** Preparation with paragraph and word-list inputs; ambiguous multiple-type candidates; duplicate detection; no persistence before approval; text and Drive approval persistence; rejection; transaction rollback and retry; pending-state concurrency; migration and documentless-analysis mappings.

**Complexity:** Large

**Status:** Completed

### Task 15.3 — Retrieve vocabulary by word type, date, and recency

**Purpose and expected outcome:** Extend the existing exact vocabulary retrieval capability so users can find saved entries using understandable type names and creation-date filters, with deterministic recent-first results.

**Subtasks:**

1. Extend `find_vocabulary` and its application-service/repository implementation to accept a word-type name, a date or inclusive date range, a month/year, and a recent-result count.
2. Resolve word-type names in the application/business layer; do not expose numeric word-type IDs to the agent.
3. Apply the active learning language and all supplied filters together.
4. Apply date conditions, ordering, and result limits in the persistence query. Recent-first ordering uses `createdAt` descending and a deterministic secondary key.
5. Update the tool description and agent instructions so date-filtered results are distinguishable from recent-first results and missing date information is clarified.
6. When the user requests German verb past-tense forms, have the agent generate Präteritum and Perfekt, including the auxiliary for Perfekt, from the retrieved saved verbs. Clearly present these forms as generated information, not persisted vocabulary fields.

**Dependencies:** Task 15.1; prior Phases 2, 5–6, and 11–13.

**Expected files/components:** `AgentApplicationTools`, `KnowledgeApplicationService`, `VocabularyManagement` and vocabulary repository contracts/adapters, vocabulary persistence queries, agent instructions, and focused tests.

**Acceptance criteria:**

- Users can retrieve vocabulary for a date, inclusive range, calendar month/year, or latest N records, and combine these with a word-type filter.
- The agent passes normalized `YYYY-MM-DD` date arguments; day/month/year numeric input is interpreted consistently, and an unresolved month-only year prompts for clarification.
- Results use the request’s active language and are ordered deterministically when recent-first ordering is requested.
- Word types are resolved and presented by name; the agent does not guess database IDs.
- A request for recent verbs returns only saved matching verbs and does not add records to fill the requested count.
- When requested, the agent includes generated Präteritum and Perfekt forms with the auxiliary verb and distinguishes them from stored data.

**Recommended tests:** Word-type name resolution; combined filters; date and inclusive range boundaries; month/year; missing-year clarification; recent-first ordering and deterministic ties; result limits applied after ordering; tool contract and agent presentation. Linguistic correctness of generated forms is not a test criterion.

**Complexity:** Medium

**Status:** Completed

### Task 15.4 — Validate the natural-language workflows end to end

**Purpose and expected outcome:** Verify that the complete agent request path selects the correct tools, handles review and approval, and preserves existing learning and document workflows.

**Subtasks:**

1. Exercise representative requests through `process_request`, including preparation, candidate presentation, approval/rejection, retrieval filters, and final response generation.
2. Verify paragraph generation continues to use saved vocabulary and grammar in the active language.
3. Verify user-text analysis and Google Drive analysis remain distinct at the source boundary and persist their expected records only after approval.
4. Verify existing direct MCP tools and settings behavior remain unaffected.

**Dependencies:** Tasks 15.2 and 15.3; prior Phases 11–14. Configured AI/database environments are required for applicable live integration checks.

**Expected files/components:** Existing agent, application, approval, MCP, persistence, and integration test suites; add focused end-to-end coverage only where existing tests do not cover the scenarios below.

**Acceptance criteria:**

The following scenarios work through the natural-language interface:

| User request (with German active where the request refers to German) | Expected behavior |
| --- | --- |
| “Provide me 10 verbs I have recently saved and show their past-tense forms.” | Retrieves the latest saved active-language verbs and generates Präteritum and Perfekt when the active language is German. |
| “Show me the vocabulary I added on 24 March 2026.” | Retrieves active-language vocabulary for that date using normalized tool arguments. |
| “Show me the vocabulary I added from 24/10/2026 to 26/10/2026.” | Interprets the dates day/month/year and retrieves the inclusive range. |
| “Show me the 10 most recently saved adjectives.” | Retrieves the latest 10 active-language adjectives, newest first. |
| “Provide me a paragraph using the words and grammar I currently know and have saved.” | Uses retrieved saved vocabulary and grammar in the active language. |
| “Read this paragraph and save new words and grammar.” | Prepares candidates and chunks for review; persists nothing before approval; approved text has analysis/chunks but no `Document`. |
| “Save the following words: gut, essen.” | Uses the same preparation and approval flow; ambiguous available word types are separate candidates. |
| “Analyse this Google Drive document…” | Preserves the current Drive metadata, scope, pending review, and approval persistence behavior. |

Also verify:

- Rejection leaves the database unchanged for both sources.
- Approved analysis and chunk writes are atomic with accepted vocabulary and grammar.
- Deleting a Drive document still cascades to its analyses and chunks; documentless text analyses are unaffected.
- Textbook retrieval and existing direct MCP tools/settings remain operational.

**Recommended tests:** Focused agent/application tests for tool selection, contracts, pending outcomes, and clarifications; PostgreSQL integration tests for documentless analyses, chunks, retrieval filters, deletion cascades, and rollback; configured natural-language checks where credentials are available. Do not test linguistic correctness of LLM-generated verb forms.

**Complexity:** Large

**Status:** Completed

## Participation and learning

- The user reviews prepared vocabulary and grammar before approval and can try both paragraph and manual-word-list inputs.
- The user can review agent interpretation of date examples and confirm active-language behavior.
- Generated verb forms are reviewed as learning assistance; correctness is not an automated acceptance gate.

## Out of scope

- Persisting conjugated verb forms in vocabulary records.
- Separate internal tools for paragraph analysis and manual word entry.
- New external MCP endpoints for internal knowledge preparation.
- Vocabulary categories, tags, or a new knowledge-management framework.
- A new pending-preparation model, entity, or generic workflow abstraction.
- Persisting `Document` records for user-provided text.
- Changing Google Drive analysis behavior beyond the shared approval/persistence changes required for documentless analyses.
- OCR, scanned-document processing, or conversation-history persistence.

## Phase completion notes

- All Phase 15 tasks are complete and the user accepted the implementation after manual validation.
- Task 15.1 confirmed and documented the shared pending-analysis lifecycle, source-specific persistence, vocabulary retrieval contract, date handling, and active-language behavior.
- Task 15.2 implemented text and word-list preparation through the existing pending-analysis workflow. The user manually verified the Claude workflow.
- Task 15.3 implemented type, date, timezone, and recency filters. The user confirmed exact-date retrieval and passed the Phase 15 manual retrieval checks.
- Task 15.4 added agent-flow coverage for normalized date retrieval, saved vocabulary and grammar in generated paragraphs, and text preparation/review; PostgreSQL integration coverage verifies documentless approval/rejection and Drive deletion behavior.
- The user ran `mvnw -Ppostgres-integration -Dtest=ApprovedAnalysisPersistenceIntegrationTest,DocumentPersistenceIntegrationTest test`: 6 tests passed with no failures, errors, or skips. Manual natural-language scenarios for Phase 15 also passed.
- The Maven package build and the default test suite excluding credential-dependent Google Drive integration classes passed. Those Drive tests require local Google Drive credentials unavailable in the implementation environment.
