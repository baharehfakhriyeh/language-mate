# Phase 6 — Semantic Knowledge Retrieval

## Phase objective

Implement semantic retrieval for vocabulary and grammar: accept a natural-language query, create its Gemini embedding, apply language and relevant metadata filters, and return matching relational records.

## Phase findings and boundaries

- Phase 2 already provides the vocabulary and grammar semantic-search repository interfaces, pgvector adapters, cosine-distance ordering, and PostgreSQL integration coverage. Reuse these; do not recreate persistence or vector-query functionality.
- Phase 4 provides `AiEmbedding` for Gemini query embedding generation and configured-dimension validation.
- Phase 5 provides managed vocabulary and grammar records with stored embeddings.
- The retrieval operation accepts a language ID explicitly. This keeps Semantic Knowledge Retrieval independent of Settings Management; Application Services can supply the active learning language when implemented in a later phase.
- The implementation plan assigns vocabulary and grammar retrieval to Phase 6 and document-chunk retrieval to Phase 13. Document-chunk retrieval, Agent workflows, and MCP tools are outside this phase.

## P6-T1 — Retrieve vocabulary and grammar semantically

**Status:** Completed

**Purpose and expected outcome:** Provide usable retrieval operations for vocabulary and grammar, reusing `AiEmbedding` and the existing semantic-search repositories. Results reflect vector ranking and preserve associated relational data.

**Subtasks:**

1. Review existing repository filters and semantic integration tests against the requirements; identify only actual gaps.
2. Add retrieval orchestration in the existing `semantic` component. Generate query vectors through `AiEmbedding` and call the appropriate repository.
3. Support existing filters: language for both types; word type for vocabulary; source analysis and lesson number where applicable.
4. Require the language ID as an explicit retrieval input, leaving active-language selection to the calling application layer.
5. Add focused tests for query embedding, repository delegation, filters, and returned results. Extend PostgreSQL integration coverage only where a requirement is not already verified.

**Dependencies:**

- **Previous phases:** Phase 2 provides repository contracts, adapters, schema, and persistence tests. Phase 4 provides `AiEmbedding`. Phase 5 provides managed knowledge records and stored embeddings.
- **Within Phase 6:** None. Vocabulary and grammar orchestration are implemented and reviewed together because they use the same embedding configuration and retrieval flow.
- **Upcoming phases:** Application Services, the Agent, and RAG workflows can call this capability later; they are not prerequisites for this phase.

**Expected files/components:** A retrieval service in the existing `semantic` package and focused tests. Existing vocabulary/grammar semantic repositories and adapters are modified only if review finds a specific missing filter or behavior.

**Acceptance criteria:**

- Vocabulary and grammar can each be searched using a natural-language query.
- Query embeddings come from `AiEmbedding`, using the configured Gemini model and dimension validation.
- Results are ordered by the existing vector-similarity query and include their relational data.
- Language filtering works for both types; vocabulary word-type and source-analysis/lesson filters work where requested.
- Existing repository behavior is reused, with no duplicate vector-query implementation.
- Retrieval does not depend directly on MCP, the AI Agent, or Data Access implementation classes.

**Recommended tests:**

- Unit tests verify that the query is embedded and the resulting vector and filters reach the correct repository.
- PostgreSQL integration tests cover ranking and filters, reusing existing semantic-search coverage and adding cases only for uncovered acceptance criteria.
- Mock `AiEmbedding` in ordinary automated tests; external Gemini calls are not required.

**Estimated complexity:** Medium.

**Participation / technical learning:** Review the query-to-vector flow together, especially why query embeddings must use the same model and dimensions as stored embeddings.

## Phase sequencing and participation

P6-T1 is one cohesive task. Repository-level vector ranking and filtering already exist; the main implementation is connecting query text to those searches through Gemini embeddings.

## Future work and exclusions

- Document-chunk retrieval is assigned to Phase 13 by the implementation plan.
- Agent workflows and MCP tools are assigned to later phases.
- Do not add new architectural components or duplicate existing persistence and vector-query functionality.

## Phase completion notes

- WBS approved by the user on 2026-11-29.
- P6-T1 was implemented and reviewed/accepted by the user; Phase 6 is complete.
- Added query-to-embedding orchestration for vocabulary and grammar in the existing Semantic Knowledge Retrieval component. The service passes language and applicable metadata filters to the existing cosine-similarity repositories and returns relational records.
- Verification: focused retrieval tests passed (3 tests); `mvn test` passed (74 tests, 7 PostgreSQL integration tests skipped); `mvn package` passed (74 tests, 7 PostgreSQL integration tests skipped); `git diff --check` passed.
- The PostgreSQL integration profile (`mvn -Ppostgres-integration verify`) could not connect to the configured database in the execution environment (`SocketException: Permission denied`). The user asked to defer this test; it was not rerun. Database-backed integration remains unverified in this phase.
