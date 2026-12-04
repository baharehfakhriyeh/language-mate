# Phase 11 — AI Agent

## Phase objective

Implement one internal Spring AI Agent that interprets natural-language requests, calls application capabilities through Spring AI `@Tool` methods, and reports clear outcomes. The Agent will use the existing provider-selection infrastructure and keep context limited to the current request.

**Existing foundations:** `AiChatClientProvider` already provides Gemini/Groq `ChatClient`s; document analysis, knowledge management, semantic retrieval, settings, and approval components exist. However, the application layer currently has no general use-case services for the Agent’s tools. The Agent must not call those business components directly, so application-level orchestration and delegation are necessary within this phase.

**Phase boundaries:** Phase 12 owns external MCP tools, including `process_request`. Phase 13 owns textbook RAG and broader learning workflows such as document-chunk retrieval and grounded textbook answers. Those capabilities are not included here.

## P11-T1 — Expose existing application workflows for Agent use

**Status: Completed**

**Purpose and expected outcome:** Provide application-level use cases that internal Agent tools can invoke for capabilities already implemented in earlier phases. This closes the current gap between the business components and the required `@Tool` boundary.

**Subtasks:**

- Add or complete Application Services operations for document-analysis preparation, knowledge operations, semantic vocabulary/grammar retrieval, and any other previously implemented workflow selected for Phase 11.
- Coordinate existing processing, analysis, settings-snapshot, pending-approval, and business-component behavior as required by each use case.
- Handle clarification when required input is missing or a requested document scope cannot be honored.
- Check for an existing analysis of the same Drive file and scope before starting a repeat analysis, asking for confirmation through the workflow when needed.
- Return results suitable for tool responses without exposing repository or persistence details.

**Dependencies:** Phases 5–10. Must precede the Agent tools that use these operations.

**Expected files/components:** New or extended `application.service` use cases and result/request types; focused tests. Existing document processing, analysis, knowledge, semantic retrieval, and pending-analysis components should be reused.

**Acceptance criteria:**

- Agent-facing use cases coordinate existing components through Application Services.
- A repeated Drive file/scope analysis is detected before analysis begins and can be confirmed.
- Unavailable requested scope is not silently broadened.
- Required approval behavior is preserved; analysis results remain pending until approval.
- No application service or Agent tool accesses repositories directly.

**Recommended tests:** Unit tests for orchestration, scope clarification, duplicate-analysis confirmation, and failure handling; integration coverage only where coordination with existing persistence or Spring wiring needs verification.

**Complexity:** Large.

## P11-T2 — Define Agent request, context, and outcome handling

**Status: Completed**

**Purpose and expected outcome:** Give Agent requests a consistent, transient lifecycle and return one of the documented outcomes: `COMPLETED`, `AWAITING_APPROVAL`, `NEEDS_CLARIFICATION`, or `FAILED`.

**Subtasks:**

- Define the request and response shapes used by the Agent’s application entry point.
- Capture the active provider and other relevant settings once per request, reusing the immutable settings snapshot behavior.
- Keep request context transient and isolated to the current invocation.
- Map application and tool results into the documented outcome types, including pending approval identifiers where applicable.
- Handle invalid input and application/provider failures with clear responses.

**Dependencies:** P11-T1 for application results; can be developed alongside P11-T3 once the request boundary is agreed.

**Expected files/components:** `agent` request/response types and request handling; tests.

**Acceptance criteria:**

- Each request uses a consistent settings snapshot, unaffected by later setting changes.
- Request context is not saved as conversation history.
- All four outcomes are represented and mapped correctly.
- Errors become clear `FAILED` responses without bypassing the application layer.

**Recommended tests:** Unit tests covering outcome mapping, missing input, application errors, and request-scoped settings/context.

**Complexity:** Medium.

## P11-T3 — Implement and register the Spring AI Agent and internal tools

**Status: Completed**

**Purpose and expected outcome:** Enable natural-language requests to select and execute existing application capabilities through Spring AI’s built-in tool-calling cycle.

**Subtasks:**

- Configure the Agent’s `ChatClient` using `AiChatClientProvider` and the request’s provider snapshot.
- Define the Agent system prompt and its behavior for tool selection, clarifications, approval, and user-facing responses.
- Implement internal `@Tool` methods for the Phase 11 application use cases, with clear names, descriptions, and argument schemas.
- Ensure every tool method delegates only to Application Services.
- Register the required tools with Spring AI and support multi-step tool calls.

**Dependencies:** P11-T1 and P11-T2. P11-T2 and P11-T3 can proceed in parallel after P11-T1 establishes the application use-case contracts.

**Expected files/components:** `agent` prompt/configuration, Agent entry point, and internal tool classes; focused tests. Reuse Spring AI and `AiChatClientProvider`; no custom tool registry or agent framework.

**Acceptance criteria:**

- Natural-language requests reach the Agent and can invoke the intended application tools.
- Multi-step tool calling works.
- Tools call Application Services only.
- Provider selection follows the request snapshot.
- Agent prompting does not take ownership of document-analysis prompts or add conversation-history persistence.

**Recommended tests:** Unit tests for tool delegation and Agent response behavior; Spring integration tests for tool registration and a controlled multi-step tool-calling cycle without live provider calls.

**Complexity:** Large.

## Dependencies and sequencing

```text
Phases 5–10
    ↓
P11-T1: Application use cases
    ↓
P11-T2: Request/context/outcomes ── P11-T3: Agent/tools
```

P11-T2 and P11-T3 may be implemented in parallel after P11-T1’s contracts are established, then integrated.

## Participation and learning

P11-T3 is the best hands-on pairing point: review the Spring AI `ChatClient` tool-calling cycle, tool descriptions/schema, and how tool results are returned to the model. P11-T1 also merits review because it determines how application orchestration supports clarification and approval without moving business logic into the Agent.

## Scope notes

- Phase 12 MCP endpoints, including external `process_request`, are not included.
- Phase 13 textbook RAG, document-chunk retrieval, and broader learning-generation workflows are not included.
- The Phase 10 WBS explicitly deferred same-file/same-scope duplicate confirmation to later request orchestration; P11-T1 includes that prerequisite because document-analysis orchestration is needed for an Agent tool.
- No requirements or architecture decision appears to need changing for this breakdown.

## Phase 14 verification note

- Verify that document content retrieval uses the Google Drive file ID as the stable source identity, while the filename is used only to select the extraction format. The relevant methods are `GoogleDriveDocumentSource.openStream(String sourceId)`, `DocumentContentExtractor.extract(String sourceId, String sourceName)`, and `DocumentAnalysisApplicationService.prepare(DocumentAnalysisRequest)`. The preparation service resolves the requested name with `GoogleDriveFileSearch.findByName(...)`, then passes `DriveFileMetadata.driveFileId()` and `DriveFileMetadata.name()` separately to the extractor. `GoogleDriveDocumentSourceIntegrationTest.verifyDownload(...)` also verifies downloads using the resolved ID.

## Phase completion notes

- P11-T1 exposed existing document-analysis, read-only knowledge, and semantic-retrieval use cases through Application Services. Duplicate document/scope analysis is detected by Drive file ID and scope; unavailable scope is not silently broadened. The approved knowledge use cases remain read-only pending a defined approval path for writes.
- P11-T2 added transient request context with a per-request settings snapshot and mapped application outcomes to `COMPLETED`, `AWAITING_APPROVAL`, `NEEDS_CLARIFICATION`, and `FAILED`.
- P11-T3 registered the single Spring AI Agent and internal tools. Tool calls delegate to Application Services, use the request's provider/language snapshot, support Spring AI's multi-step tool cycle, and preserve approval/clarification outcomes. No conversation history was added.
- Verification recorded in task completion reports: focused Agent/request/tool tests passed (18 in the final focused run); the Maven package build succeeded. An earlier Phase 11 focused run reported 24 passing tests. The user's reported suite result after P11-T1 was 156 tests, 0 failures, 0 errors, and 9 skipped.
- The later full-suite run after P11-T3 reported 172 tests, 0 failures, 6 errors, and 9 skipped. All 6 errors were Google Drive integration context failures caused by `AccessDeniedException` for `C:\Users\Bahareh\.languagemate\credentials\google-drive-tokens`; this environment issue remains recorded for follow-up, while focused Phase 11 tests and package build passed.
- No Phase 11 implementation tasks remain. Phase 12 external MCP tools and Phase 13 textbook RAG remain outside this phase.
