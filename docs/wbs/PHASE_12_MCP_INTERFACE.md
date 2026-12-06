# Phase 12 — MCP Interface

## Phase objective

Expose LanguageMate capabilities through MCP Streamable HTTP on a loopback-only endpoint, using the existing Agent and Application Services. MCP remains an external interface: it validates and maps tool arguments, delegates operations, and maps results to MCP responses. It does not access repositories or implement business workflows. The AI Agent continues to invoke application functionality through its existing internal Spring AI tools and does not access repositories directly.

**Existing foundations:** The MCP Streamable HTTP server configuration and loopback access boundary are present. `LanguageMateAgent`, the Application Services, settings management, and Google Drive metadata search are implemented. This phase adds the external MCP tool implementation and the client connection guidance needed to use it.

**Transport decision note:** The original WBS was drafted for STDIO. The user subsequently decided to use Streamable HTTP instead. This decision supersedes the STDIO wording in this WBS and aligns Phase 12 with `AGENTS.md`, `docs/ARCHITECTURE.md`, `docs/MCP_DESIGN.md`, and `docs/IMPLEMENTATION_PLAN.md`. The HTTP endpoint uses the port configured through Spring Boot's `server.port`; client configuration must use that same port.

**Source of truth:** `docs/MCP_DESIGN.md` defines the contracts for exactly seven external tools: `process_request`, `get_document_metadata`, `approve_analysis`, `reject_analysis`, `get_settings`, `change_active_language`, and `change_active_ai_provider`.

## P12-T1 — Expose the seven MCP tools with their documented contracts

**Status: Completed**

**Purpose and expected outcome:** Register the seven external MCP tools with the names, arguments, descriptions, and response shapes documented in `docs/MCP_DESIGN.md`.

**Subtasks:**

- Implement `process_request`, delegating to the existing `LanguageMateAgent`.
- Implement the six direct tools, delegating to existing Application Services.
- Validate and map arguments at the MCP boundary, including `pendingAnalysisId` for approval and rejection.
- Return predictable, understandable success and error responses without exposing internal exception details or credentials.

**Dependencies:** Phases 3, 7, 10, and 11. Can proceed independently of P12-T2 using the existing MCP dependency and Streamable HTTP configuration.

**Expected files/components:** New MCP interface classes under `com.fkhr.languagemate.mcp` and focused automated unit tests. Reuse `LanguageMateAgent`, existing Application Services, settings management, and Drive metadata search. No new architectural layer is expected.

**Acceptance criteria:**

- All seven documented tools are registered with contracts matching `docs/MCP_DESIGN.md`.
- `process_request` delegates to `LanguageMateAgent`; direct tools delegate to Application Services.
- Inputs are validated and mapped according to the documented contracts.
- Approval and rejection accept `pendingAnalysisId`.
- Responses are predictable and actionable; internal details and secrets are not exposed.
- MCP tool code contains no repository access or business workflows; the AI Agent remains repository-independent.
- Relevant focused automated tests pass, and the implementation has been reviewed against the documented tool contracts.

**Recommended tests:** Focused unit tests for delegation, argument validation, response mapping, and error sanitization. Cover representative success and failure cases, including invalid or unavailable pending identifiers. Avoid redundant scenarios and extra testing infrastructure.

**Complexity:** Large.

## P12-T2 — Connect an MCP client over Streamable HTTP

**Status: Completed**

**Purpose and expected outcome:** Ensure the packaged application can be launched as an MCP Streamable HTTP server and provide concise instructions for the user to configure and manually verify ChatGPT Desktop connectivity.

**Subtasks:**

- Review the existing Streamable HTTP server, loopback-bound address, and logging configuration; change configuration only where needed.
- Document the application launch command and required local configuration for ChatGPT Desktop.
- Provide concise manual verification steps for HTTP connection and MCP tool discovery. The client URL must use the port configured by `server.port`. Codex will not configure or interact with ChatGPT Desktop.

**Dependencies:** Independent of P12-T1 for implementation and launch guidance. Tool discovery verification requires P12-T1 to be complete. P12-T3 depends on both P12-T1 and P12-T2.

**Expected files/components:** Potential updates to `application.yml` or logging configuration and concise MCP launch/configuration instructions in existing project documentation. No new architecture is expected.

**Acceptance criteria:**

- Streamable HTTP configuration and launch guidance are implemented and reviewed; relevant automated checks pass.
- The user has actionable manual steps to configure ChatGPT Desktop and verify server startup and tool discovery.
- HTTP connectivity and tool discovery are marked manually verified only after the user reports the results.

**Codex automated checks:** Review relevant configuration and run only focused automated checks needed to verify implemented changes. Do not launch or interact with ChatGPT Desktop, configure its MCP connection, or perform manual discovery.

**User manual verification:**

1. **Activity:** Add the documented LanguageMate launch command and required environment/configuration to ChatGPT Desktop's MCP settings, then start or reconnect the server.
   **Preparation:** Ensure the project is built and required local settings/secrets are available as described in the setup instructions.
   **Expected result:** ChatGPT Desktop connects to the local Streamable HTTP endpoint on the configured port without a connection or protocol error.
   **Report back:** Whether it connected; if not, provide the displayed error text and relevant launch output (with secrets removed).
2. **Activity:** Inspect the connected server's available tools in ChatGPT Desktop.
   **Preparation:** Complete the connection step above; P12-T1 must be implemented.
   **Expected result:** The seven tools listed in `docs/MCP_DESIGN.md` are discoverable.
   **Report back:** The discovered tool names, or the error/output showing which tools were missing.

**Complexity:** Medium.

## P12-T3 — Verify end-to-end MCP operations and failure behavior

**Status: Completed**

**Purpose and expected outcome:** Complete focused automated verification of MCP routing and provide user-run ChatGPT Desktop activities for advanced, real-client interaction checks.

**Subtasks:**

- Add or run only focused automated tests for MCP registration/routing and representative success and failure mapping, without live AI calls where possible.
- Review that Agent clarification and approval outcomes and direct-operation results are represented correctly at the MCP boundary.
- Provide concise manual ChatGPT Desktop steps for representative Agent-driven and direct operations, including approval/rejection and an error case.
- Analyze the user's reported manual results and help resolve issues; do not mark manual checks complete before the user reports them.

**Dependencies:** P12-T1 and P12-T2. Depends on prior phase functionality for the workflows exercised.

**Expected files/components:** MCP-focused automated tests and, if useful, concise additions to existing MCP usage instructions. No new architectural component expected.

**Acceptance criteria:**

- Relevant focused automated tests pass for representative routing, response mapping, and failure handling.
- Code review confirms MCP delegates through the documented boundaries and does not expose sensitive details.
- Complete MCP interactions through ChatGPT Desktop are marked manually verified only after the user reports results.

**Codex automated checks:** Run relevant focused automated tests during implementation, fix issues they identify, and review the implementation against `docs/MCP_DESIGN.md`. Avoid redundant integration tests or elaborate infrastructure.

**User manual verification:**

1. **Activity:** Call `process_request` with a request that exercises an existing Agent workflow, then call it with a request that requires clarification or yields an approval-pending result where available.
   **Preparation:** Complete P12-T2 connection and discovery checks; use the necessary configured services. Do not approve or persist anything unless you intend to do so.
   **Expected result:** The response clearly reflects the completed, clarification-needed, or awaiting-approval outcome and includes the pending identifier when applicable.
   **Report back:** The outcome and response text, with any sensitive content removed; include any error shown.
2. **Activity:** Call a representative direct tool such as `get_settings`, then exercise approval or rejection using a valid pending analysis when one is available.
   **Preparation:** Have a pending analysis for approval/rejection; otherwise report that this case could not be run. Avoid changing settings unless you intend the change.
   **Expected result:** Direct operations return clear results, and approval/rejection process the pending analysis as documented.
   **Report back:** Which operations were run, their outcomes, and any displayed error.
3. **Activity:** Try a representative invalid input, such as an unavailable pending identifier.
   **Preparation:** Use a clearly nonexistent identifier and do not use real credentials or secrets as input.
   **Expected result:** The client receives a clear actionable error without a stack trace or sensitive implementation details.
   **Report back:** The response/error text and whether it exposed unexpected internal details.

**Complexity:** Medium.

**Completion notes:** The user manually verified the MCP connection and tool discovery, Agent requests including clarification and document-analysis approval, successful approval and database persistence, rejection, settings retrieval, and failure for an unknown pending analysis ID. A learned-vocabulary request through `process_request` also returned the expected German words and examples. Focused MCP and document-analysis tests passed, and the Maven package build succeeded. The document-analysis workflow now retries malformed structured output through Spring AI schema validation; its focused test covers a truncated response followed by a corrected result.

## Dependencies and sequencing

```text
Prerequisite phases 1, 3, 7, 10, 11
             ├── P12-T1: Seven MCP tools ──┐
             └── P12-T2: HTTP connection guide┴── P12-T3: Automated review and user-run interaction checks
```

P12-T1 and P12-T2 can begin independently. P12-T2's tool discovery check requires P12-T1 to be complete. P12-T3 depends on both tasks.

## Participation and learning

The user performs all advanced manual testing requiring ChatGPT Desktop and real MCP interaction. Codex implements functionality, writes and runs focused automated tests, fixes issues identified by those tests, and reviews tool contracts. The user reports manual results; Codex then analyzes them and assists with any issues. Manual verification remains pending until results are reported.

## Scope notes

- Do not add MCP tools beyond the seven defined in `docs/MCP_DESIGN.md`, MCP resources/prompts, or new architectural layers.
- Phase 13 RAG and broader learning workflows are future work and are excluded.
- Do not duplicate the existing Agent, Application Services, settings management, Drive metadata search, or Streamable HTTP configuration unless a focused change is required to satisfy this phase.
- No unresolved architectural or technical decision is identified for this WBS.
