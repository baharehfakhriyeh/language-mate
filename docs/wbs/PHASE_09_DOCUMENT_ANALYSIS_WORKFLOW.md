# Phase 9 — Document Analysis Workflow

## Phase objective

Turn scoped, chunked content from Document Processing into validated vocabulary and grammar results with prepared embeddings. Return the result to Application Services without persisting anything or managing approval.

## Phase findings and boundaries

- Phase 8 provides in-memory scoped text and `PreparedDocumentChunk`.
- Phase 4 provides Gemini/Groq chat-client integration and Gemini embedding generation.
- Phase 5 provides vocabulary and grammar models, validation rules, and embedding-content conventions. Document and chunk persistence models are also present.
- The workflow owns analysis prompts, structured output, interpretation, and analysis-specific validation. Document Processing remains responsible for extraction, scope selection, and chunking. Application Services coordinates the wider use case and approval.
- Phase 9 prepares vocabulary, grammar, and document-chunk embeddings before approval. It may use the existing Gemini embedding integration, but must not use Knowledge Management save operations to prepare them.
- Phase 10 owns pending analysis, approval, and atomic persistence. Phase 9 returns a prepared result for that handoff and creates no database records.
- Application orchestration, pending state, approval/rejection, database writes, duplicate-analysis checks, AI Agent/MCP work, RAG, and OCR are outside this phase.
- No unresolved technical decision was identified during planning. Structured fields follow existing models and database rules; word types map to existing seeded reference values.

## Task sequencing

P9-T1 precedes P9-T2. P9-T1 obtains structured AI analysis. P9-T2 validates and enriches that response into the complete result Application Services can hand off to Phase 10.

## P9-T1 — Produce structured vocabulary and grammar analysis

**Status:** Completed.

**Purpose and expected outcome:** Given prepared document chunks, a learning language, and the request's provider configuration snapshot, invoke the selected chat model and return structured vocabulary and grammar candidates.

**Subtasks:**

1. Define the workflow's input and structured response models using existing vocabulary and grammar fields.
2. Add document-analysis prompts to the workflow, including the target learning language and supplied content.
3. Invoke the chat model through the existing AI Provider Integration, using the provider snapshot supplied by the caller.
4. Interpret structured model output into workflow-owned candidate data.

**Dependencies:** Phase 4 AI Provider Integration; Phase 8 Document Processing; Phase 5 vocabulary and grammar models. No dependency on Phase 10.

**Expected files/components:** New workflow classes under `application.workflow` (or the established workflow package, if present); focused tests. Reuse `AiChatClientProvider`, existing vocabulary/grammar data conventions, and `PreparedDocumentChunk`.

**Acceptance criteria:**

- The workflow can analyse prepared content for vocabulary and grammar in the requested learning language.
- Prompt ownership remains in Document Analysis Workflow; AI Provider Integration only executes the request.
- The selected provider comes from an immutable request snapshot passed into the workflow.
- Structured output maps to existing vocabulary fields, including required word type and translations, and grammar title and explanation.
- No database or approval operations occur.

**Recommended tests:** Prompt input includes language and supplied content; structured response maps correctly; Gemini and Groq selection follows the supplied snapshot; provider errors propagate as workflow failures.

**Estimated complexity:** Medium.

## P9-T2 — Validate analysis and prepare embeddings

**Status:** Completed.

**Purpose and expected outcome:** Validate the AI candidates, generate required Gemini embeddings for vocabulary, grammar, and document chunks, and return a complete prepared analysis result for Application Services.

**Subtasks:**

1. Validate required fields and domain rules, including non-empty vocabulary words, supported word types, at least one non-empty translation, and non-empty grammar titles and explanations.
2. Reject missing, malformed, incomplete, or invalid AI output with a meaningful workflow error.
3. Generate vocabulary and grammar embeddings using the established embedding-content rules, and generate embeddings for each supplied document chunk.
4. Assemble structured knowledge, embedded chunks, and relevant source metadata into an in-memory result for Application Services.

**Dependencies:** P9-T1; Phase 4 Gemini embedding integration; Phase 5 validation and embedding-content conventions; Phase 8 chunk metadata. Phase 10 consumes the prepared result later.

**Expected files/components:** Prepared-analysis result model and validation/embedding logic in the document-analysis workflow package; focused unit tests. Reuse `AiEmbedding`, `PreparedDocumentChunk`, and existing domain models where suitable.

**Acceptance criteria:**

- Invalid or incomplete results fail before being returned as prepared.
- Embeddings use the configured Gemini model and expected dimensions, regardless of the active chat provider.
- Vocabulary and grammar embeddings follow the content rules in `DATABASE_DESIGN.md`; document chunk embeddings retain associated content and metadata.
- The returned result is entirely in memory and can be passed to a later approval workflow.
- No repositories are called and no data is persisted.

**Recommended tests:** Valid response produces a prepared result; missing required fields and invalid word types fail; embedding failure prevents a prepared result from being returned; wrong-dimension or missing embeddings fail; chunk order and page/lesson metadata are preserved.

**Estimated complexity:** Medium.

## Sequencing and participation

P9-T1 → P9-T2. The AI prompts, structured-output shape, and handling of uncertain model responses are good areas for pair programming and direct review because they affect model reliability and the data Phase 10 may present for approval.

## Future-phase work excluded

- Pending analysis lifecycle and approval/rejection operations.
- Persistence of document, analysis, chunk, vocabulary, grammar, and embedding records.
- Application Services orchestration or MCP/AI Agent integration.
- Semantic retrieval, RAG, OCR, and scanned-document processing.

## Phase completion notes

- WBS approved by the user on 2026-12-03.
- P9-T1 and P9-T2 were implemented, reviewed, and approved by the user on 2026-12-04; both task statuses are recorded together here at phase end, following `AGENTS.md`.
- P9-T1 added workflow-owned structured vocabulary and grammar analysis using the request's immutable provider/settings snapshot. Focused tests cover prompt content, structured mapping, provider selection, and provider failure propagation.
- P9-T2 added candidate validation, word-type-name validation against seeded values, a shared vocabulary/grammar embedding-text builder, and in-memory preparation of vocabulary, grammar, and chunk embeddings. Chunk order and page/lesson metadata are retained. No persistence or approval orchestration was added.
- Focused workflow and knowledge-management tests passed: 33 tests, 0 failures, 0 errors, 0 skipped. `git diff --check` passed.
- `mvn -DskipTests package` passed. Full `mvn package` ran 128 tests with 0 failures, 6 errors, and 7 skipped; the errors were Spring Boot integration tests unable to connect to PostgreSQL (`Permission denied: getsockopt`).
- Prepared vocabulary candidates retain the validated word-type name. Resolving that name to the database-generated word-type ID remains for the later persistence/application phase.
- Phase 9 is complete. The next roadmap phase is Phase 10 — Approval and Persistence; implementation awaits the user's assignment.
- The workspace contained uncommitted Phase 8 changes when this WBS was prepared; those files were not modified as part of WBS approval.
