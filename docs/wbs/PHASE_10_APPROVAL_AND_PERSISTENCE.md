# Phase 10 — Approval and Persistence

## Phase objective

Keep a prepared document analysis in memory until the user approves or rejects it. On approval, save the document metadata, analysis, chunks, vocabulary, grammar, and prepared embeddings in one transaction. A failed approval must roll back all database writes and leave the pending analysis available to retry.

## Findings and scope

- Phases 2 and 5 provide document and knowledge models, repositories, persistence adapters, and vocabulary/grammar management. Phase 8 provides scope requests and prepared chunks. Phase 9 provides validated analysis data and prepared embeddings.
- There is no Application Services approval or pending-analysis lifecycle in the current source.
- The prepared analysis does not include Drive metadata or requested scope. The existing `DriveFileMetadata` and `DocumentScopeRequest` types will carry those alongside it.
- Existing vocabulary and grammar `create` methods generate embeddings. Approval must persist Phase 9's prepared embeddings without generating them again.
- Application Services owns approval orchestration and the transaction; business components own their persistence interfaces. Document Management currently exposes repositories but no management service. Knowledge Management has management services but no word-type lookup by name. The persistence task adds only component operations required for this workflow.
- Requirements and `AGENTS.md` require asking before reanalysing the same Drive file and scope. That check must happen before analysis starts, so it belongs in future analysis-request orchestration rather than the approval lifecycle. Phase 10 does not satisfy that requirement by itself; it must be assigned when that orchestration is planned.

## Task sequence

`P10-T1 → P10-T2`

P10-T1 implements pending state and guarded lifecycle operations. P10-T2 uses those operations to save approved data atomically.

## P10-T1 — Manage pending analysis lifecycle

**Status:** Completed.

**Purpose and expected outcome:** Keep prepared analyses in memory until approval or rejection. Provide unique temporary IDs and concurrency-safe lifecycle operations, including retry after an approval failure.

**Subtasks:**

1. Define the pending item to hold Drive metadata, requested scope, prepared analysis, and processing state.
2. Register pending items under unique `pendingAnalysisId` values and support lookup.
3. Guard approval and rejection claims so concurrent operations cannot process the same item.
4. Remove items after successful approval or rejection, and restore approval failures to `PENDING_APPROVAL`.

**Dependencies:** Phase 8 scope/chunk data and Phase 9 prepared analysis. Independent of P10-T2.

**Expected files/components:** New pending-analysis model and lifecycle service under the existing application package; focused unit tests. Reuse `DriveFileMetadata`, `DocumentScopeRequest`, and `PreparedDocumentAnalysis`.

**Acceptance criteria:**

- A pending analysis can be registered and retrieved by its temporary ID.
- Pending items exist only in memory and disappear on application restart.
- Only one approval or rejection operation can claim a pending item at a time.
- Successful approval or rejection removes the item.
- Failed approval restores the item for retry.
- Registration and rejection create no database records.

**Recommended tests:** Unit tests for registration, lookup, unknown IDs, claim conflicts, completion, rejection, and failure restoration, including concurrent claim attempts.

**Estimated complexity:** Medium.

## P10-T2 — Persist approved analysis atomically

**Status:** Completed.

**Purpose and expected outcome:** Save document metadata, analysis, chunks, vocabulary, grammar, and prepared embeddings as one approved operation. Return the database-generated `analysisId`; on failure, roll back all database writes and leave the pending item retryable.

**Subtasks:**

1. Add Application Services approval orchestration with one transaction spanning all approved records.
2. Reuse an existing document for the same Drive file; otherwise save its metadata, then create a new analysis with the requested scope.
3. Coordinate Document Management persistence for the analysis and embedded chunks.
4. Coordinate Knowledge Management persistence for vocabulary, grammar, and prepared embeddings. Resolve word-type names to database IDs through the owning component rather than assuming generated IDs.
5. Ensure transaction failure restores the pending item through P10-T1's lifecycle operations.
6. Return the saved `analysisId` and a concise result summary.

**Dependencies:** P10-T1; Phase 2 persistence; Phase 5 Knowledge Management; Phase 8 scope/chunk metadata; Phase 9 prepared embeddings.

**Expected files/components:** Application Services approval orchestration; narrowly scoped Document Management and Knowledge Management operations where required; repository support only where existing contracts are insufficient; unit and PostgreSQL integration tests. No MCP or AI Agent interface.

**Acceptance criteria:**

- Nothing is persisted before approval.
- Approval writes all required records in a single database transaction.
- Existing document metadata is reused, and each approved analysis creates a new analysis record rather than overwriting one.
- Prepared embeddings and model names are stored without regenerating embeddings.
- Any persistence failure rolls back all database changes and restores the pending item.
- Rejection creates no database records.

**Recommended tests:** Unit tests for scope and candidate mapping, generated IDs, and word-type resolution; PostgreSQL integration tests for successful approval, document reuse, and rollback after a persistence failure.

**Estimated complexity:** Large.

## Dependencies, participation, and exclusions

- **Previous phases:** Phase 2 persistence; Phase 5 Knowledge Management; Phase 8 Document Processing; Phase 9 Document Analysis Workflow.
- **Future work:** Same-file/same-scope duplicate confirmation must be enforced before analysis begins in future analysis-request orchestration. MCP approval tools and AI Agent integration remain later-phase work.
- **AI participation:** No new AI behavior is planned. Embeddings are prepared in Phase 9. A useful learning focus is Spring transaction boundaries across component services and restoring pending in-memory state after database rollback.
- **Not included:** Persistent pending storage, expiration, scheduled cleanup, duplicate-analysis confirmation in this approval task, direct prompt-created knowledge approval, MCP tools, AI Agent work, RAG, or schema redesign.

## Phase completion notes

- WBS approved by the user on 2026-12-04.
- P10-T1 implementation and its focused lifecycle/concurrency unit tests are complete and accepted.
- P10-T2 implementation, unit tests, and PostgreSQL integration tests for successful persistence and rollback with pending-item restoration are complete and accepted.
- Verification: The Maven `postgres-integration` profile completed successfully with 148 tests, 0 failures, 0 errors, and 0 skipped. PostgreSQL integration tests and the Flyway migration test ran successfully.
- Phase 10 has no remaining WBS tasks and is complete.
