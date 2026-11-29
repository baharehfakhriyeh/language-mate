# Phase 5 — Knowledge Management

## Phase objective

Provide validated vocabulary and grammar management, with consistent normalized fields and embeddings kept in sync with relational records.

## Phase findings and boundaries

- Phase 2 already provides vocabulary and grammar models, repository interfaces, database adapters, schema constraints, and persistence tests. Reuse these rather than duplicating persistence functionality.
- Phase 4 provides `AiEmbedding`, which generates Gemini embeddings and checks their configured dimensions.
- Embeddings must be regenerated only when embedding-relevant content changes. A create or update must fail if its required embedding cannot be generated or persisted.
- Approved embedding inputs: vocabulary uses `word`, `translations`, and available `article` and `pluralForm`; grammar uses `title` and `explanation`. Other fields are excluded. The vocabulary word type name is not resolved or included.
- The configured embedding model name is exposed by `AiEmbedding` for persistence metadata.
- Vocabulary and grammar create/update operations own their transactions for now. This transaction ownership may move to Application Services when that layer is implemented.
- Semantic-search repository interfaces and adapters are already present, but semantic retrieval belongs to Phase 6. This phase does not repeat or expand that work. Filtered retrieval can use the existing knowledge repositories.
- Knowledge Management implements and validates domain operations. Application Services coordinates approval before changes that require user approval. Agent and MCP access belong to later phases.

## P5-T1 — Implement vocabulary management

**Status:** Completed

**Purpose and expected outcome:** Provide vocabulary creation, filtered retrieval, updates, and deletion using the existing model and repository contracts. Enforce vocabulary rules and uniqueness consistently.

**Subtasks:**

1. Inspect and reuse the existing vocabulary model, repositories, adapters, constraints, and test patterns.
2. Implement creation and update validation, including mandatory word type and at least one non-empty translation.
3. Preserve the display word while normalizing it by trimming, collapsing repeated whitespace, and lowercasing.
4. Enforce uniqueness by language, normalized word, and word type, handling database conflicts consistently.
5. Implement retrieval through the existing filters and deletion through the existing repository.

**Dependencies:** Phase 2 knowledge persistence. P5-T3 is required for create/update embedding consistency; implementation can proceed alongside P5-T2 if the integration points are agreed.

**Expected files/components:** New vocabulary management service under `knowledge`; focused tests. Reuse `Vocabulary`, `VocabularyRepository`, `VocabularyEmbeddingRepository`, and existing persistence adapters.

**Acceptance criteria:**

- Vocabulary can be created, retrieved by supported filters, updated, and deleted.
- A word type is required, and at least one translation must be non-empty.
- The display word is preserved and `normalizedWord` follows the documented normalization rules.
- Duplicate vocabulary for the same language, normalized word, and word type is rejected without partial persistence.
- Examples may be empty.

**Recommended tests:** Unit tests for validation, normalization, duplicate detection, and filter delegation; integration coverage for uniqueness and delete behavior against PostgreSQL.

**Complexity:** Medium.

## P5-T2 — Implement grammar management

**Status:** Completed

**Purpose and expected outcome:** Provide grammar creation, retrieval, updates, and deletion with documented normalization and uniqueness rules.

**Subtasks:**

1. Inspect and reuse the existing grammar model, repositories, adapters, and constraints.
2. Validate required grammar fields and normalize titles by trimming, collapsing repeated whitespace, and lowercasing.
3. Enforce uniqueness by language and normalized title, including database conflict handling.
4. Implement retrieval through the existing grammar filters and deletion through the existing repository.

**Dependencies:** Phase 2 grammar persistence. P5-T3 is required for create/update embedding consistency; otherwise independent of P5-T1.

**Expected files/components:** New grammar management service under `knowledge`; focused tests. Reuse `Grammar`, `GrammarRepository`, `GrammarEmbeddingRepository`, and existing adapters.

**Acceptance criteria:**

- Grammar can be created, retrieved by supported filters, updated, and deleted.
- The display title is preserved and `normalizedTitle` follows the documented rules.
- Duplicate grammar for the same language and normalized title is rejected without partial persistence.
- Required fields are validated.

**Recommended tests:** Unit tests for validation, normalization, duplicate detection, and retrieval; integration coverage for uniqueness and delete behavior against PostgreSQL.

**Complexity:** Medium.

## P5-T3 — Keep vocabulary and grammar embeddings consistent

**Status:** Completed

**Purpose and expected outcome:** Generate and persist embeddings as part of vocabulary and grammar create/update operations, so required embedding failures cannot leave partially saved knowledge.

**Subtasks:**

1. Define the embedding text from the existing vocabulary and grammar fields that are relevant to semantic retrieval.
2. Reuse `AiEmbedding` to generate vectors using the configured Gemini model and dimensions.
3. Persist or replace the corresponding embedding when a record is created or embedding-relevant content changes.
4. Avoid regeneration for changes to fields that do not affect the embedding text.
5. Ensure create/update database work rolls back if embedding generation or persistence fails; rely on database cascade behavior for deletion.

**Dependencies:** Phase 2 embedding repositories and schema; Phase 4 `AiEmbedding`. Coordinates with P5-T1 and P5-T2.

**Expected files/components:** Knowledge management services and tests; reuse `VocabularyEmbedding`, `GrammarEmbedding`, their repositories, and `AiEmbedding`. No new AI provider or persistence abstraction is planned.

**Acceptance criteria:**

- Successful vocabulary and grammar creates persist their relational records and corresponding embeddings.
- Embedding-relevant updates replace the embedding; unrelated updates do not regenerate it.
- An embedding generation or persistence failure prevents a create/update from committing.
- Deleting vocabulary or grammar removes its embedding through the existing cascade.
- Embeddings continue to use the configured Gemini model and dimension contract.

**Recommended tests:** Unit tests with a mocked `AiEmbedding` for generated text, regeneration conditions, and provider errors; PostgreSQL integration tests for transactional rollback and relational/embedding consistency.

**Complexity:** Large.

**Participation:** User implementation with pair-programming or review recommended. Learning focus: selecting embedding input fields, Spring transaction behavior, and keeping derived vectors aligned with source records.

## Phase sequencing and parallel work

P5-T1 and P5-T2 can be developed independently. P5-T3 depends on the Phase 2 persistence contracts and Phase 4 embedding integration, and must be integrated with both CRUD tasks before their create/update behavior meets acceptance criteria. The tasks are otherwise sequential only at integration time.

## Previous-phase dependencies

- **Phase 2:** Vocabulary/grammar models, repository interfaces, persistence adapters, schema constraints, and persistence tests.
- **Phase 4:** `AiEmbedding` generation and configured dimension validation.

## Future work and exclusions

- Semantic query generation and search behavior belong to Phase 6.
- Document analysis and prepared analysis data belong to Phases 8–9.
- Approval orchestration for direct changes and approved analysis persistence belongs to Phase 10.
- Agent-driven operations belong to Phase 11.
- MCP interface belongs to Phase 12.
- Do not duplicate existing persistence or semantic-search implementations, or introduce new architectural components or abstractions for these tasks.

## Phase completion notes

- WBS accepted by the user on 2026-11-29.
- P5-T1, P5-T2, and P5-T3 were implemented and accepted by the user; Phase 5 is complete.
- Vocabulary embeddings use the word, translations, and available article and plural form. Grammar embeddings use title and explanation. The same input construction is used for creation and update comparisons; excluded fields do not trigger regeneration.
- The Gemini embedding model name is exposed through `AiEmbedding` and stored with generated embedding records.
- `@Transactional` is applied to vocabulary and grammar create/update operations so relational and embedding persistence share a transaction. Application Services may take ownership in a later phase.
- Verification: focused embedding and knowledge tests passed (26 tests); focused transaction follow-up tests passed (20 tests); full `mvnw test` passed (71 tests, no failures). Seven PostgreSQL integration tests were skipped because the PostgreSQL integration profile was not enabled.
