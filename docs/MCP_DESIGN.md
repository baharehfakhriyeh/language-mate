# LanguageMate — MCP Design

## 1. Purpose

This document defines the Model Context Protocol (MCP) interface for LanguageMate.

It describes:

- The MCP transport and interaction model.
- The tools exposed to MCP clients.
- Tool responsibilities and input/output expectations.
- How MCP operations are routed to the AI Agent or Application Services.
- How approval workflows are handled.
- The distinction between MCP tools and internal Spring AI tools.

The application must remain independent of any specific MCP client.

## 2. MCP Architecture

### 2.1 Transport

The MVP uses **MCP Streamable HTTP** at the default `/mcp` endpoint. The server binds to `127.0.0.1` for local use.

LanguageMate runs as a local Java 25 Spring Boot web application. The user starts the application, and an MCP client connects to `http://127.0.0.1:8080/mcp`.

MCP is an external interface to the application. Business logic must not depend on MCP-specific classes or protocols.

### 2.2 Supported MCP capabilities

The MVP exposes MCP tools only.

MCP resources and MCP prompts are not required.

### 2.3 Tool categories

MCP tools are divided into two categories.

**Direct application tools**

These tools invoke Application Services directly. They are appropriate for operations that do not require natural-language interpretation or AI planning.

**Agent-driven tool**

This tool sends a natural-language request to the AI Agent. The agent interprets the request and invokes internal application tools as needed.

| Category     | Tool                        |
| ------------ | --------------------------- |
| Agent-driven | `process_request`           |
| Direct       | `get_document_metadata`     |
| Direct       | `approve_analysis`          |
| Direct       | `reject_analysis`           |
| Direct       | `get_settings`              |
| Direct       | `change_active_language`    |
| Direct       | `change_active_ai_provider` |

## 3. Routing and Responsibilities

### 3.1 Direct operations

Direct MCP tools delegate to Application Services.

```text
MCP Client
    |
    v
MCP Interface
    |
    v
Application Services
    |
    v
Relevant Business Component
```

The MCP Interface validates and maps arguments, then delegates the operation. It does not implement business rules or persistence logic.

### 3.2 Agent-driven requests

The `process_request` tool delegates natural-language requests to the AI Agent.

```text
MCP Client
    |
    v
MCP Interface
    |
    v
AI Agent
    |
    v
Spring AI @Tool
    |
    v
Application Services
    |
    v
Relevant Business Components
```

The AI Agent uses AI Provider Integration for model interaction.

Every internal Spring AI `@Tool` method delegates to Application Services only. The AI Agent must not access repositories or business-management components directly.

### 3.3 MCP tools versus Spring AI tools

These are separate tool mechanisms serving different purposes.

**MCP tools**

- Exposed to external MCP clients.
- Defined and registered by the MCP Interface.
- Provide the application's external interaction contract.

**Spring AI `@Tool` methods**

- Registered with the AI Agent's chat model.
- Used internally by the AI Agent to invoke application capabilities.
- Delegate to Application Services.
- Are not additional MCP endpoints.

Spring AI handles the internal tool-calling mechanism. A custom tool registry or execution framework is not needed for the MVP.

## 4. MCP Tool Specifications

### 4.1 `process_request`

<badge color="success">Agent-driven</badge>

**Purpose**

Accepts a natural-language request and delegates it to the AI Agent.

This is the primary interaction tool for intelligent language-learning workflows.

**Input**

| Parameter | Type   | Required | Description                   |
| --------- | ------ | -------- | ----------------------------- |
| `request` | string | Yes      | Natural-language user request |

Example:

```json
{
  "request": "Analyse lesson 2 of my German textbook and prepare its vocabulary and grammar."
}
```

**Processing**

1. Receive the request.
2. Delegate it to AI Agent.
3. AI Agent interprets the intent.
4. AI Agent selects and invokes the appropriate internal Spring AI tools.
5. The tools delegate to Application Services.
6. AI Agent processes the results and generates the response.

**Output**

The response should contain:

- A clear result or explanation.
- Any relevant structured information.
- An outcome indicating whether the request completed, requires approval, needs clarification, or failed.
- A `pendingAnalysisId` when an analysis is awaiting approval.

Possible outcomes:

| Outcome               | Meaning                                                    |
| --------------------- | ---------------------------------------------------------- |
| `COMPLETED`           | The requested operation completed successfully             |
| `AWAITING_APPROVAL`   | A proposed change or analysis is waiting for user approval |
| `NEEDS_CLARIFICATION` | Additional information is required                         |
| `FAILED`              | The operation could not be completed                       |

The response should provide enough information for the MCP client to present the result clearly.

### 4.2 `get_document_metadata`

<badge>Direct</badge>

**Purpose**

Retrieves metadata for documents stored in Google Drive without downloading or extracting their content.

**Input**

| Parameter | Type   | Required | Description                      |
| --------- | ------ | -------- | -------------------------------- |
| `query`   | string | Yes      | Exact full document filename, including its extension |

Example:

```json
{
  "query": "German textbook.docx"
}
```

**Processing**

1. MCP Interface receives the request.
2. Application Services invokes Google Drive Integration.
3. Google Drive Integration looks up the exact full filename among supported files and retrieves its metadata. Partial names do not match.
4. Application Services returns the result.

This operation does not invoke the AI Agent.

**Output**

For the exact matching document, return the available metadata. Return an empty document list when no exact filename match exists.

| Field         | Type   | Description                      |
| ------------- | ------ | -------------------------------- |
| `driveFileId` | string | Google Drive file identifier     |
| `name`        | string | File name                        |
| `mimeType`    | string | File MIME type                   |
| `webViewLink` | string | Link to the file in Google Drive |
| `fileSize`    | number | File size in bytes               |

No document or analysis records are created by this operation.

### 4.3 `approve_analysis`

<badge>Direct</badge>

**Purpose**

Approves a pending analysis, whether prepared from a Google Drive document or user-provided text, and persists its prepared data.

**Input**

| Parameter           | Type   | Required | Description                        |
| ------------------- | ------ | -------- | ---------------------------------- |
| `pendingAnalysisId` | string | Yes      | Identifier of the pending analysis |

Example:

```json
{
  "pendingAnalysisId": "pending-123"
}
```

**Processing**

1. MCP Interface delegates the operation to Application Services.
2. Application Services locates and claims the pending analysis.
3. The operation transitions its state to `APPROVING`.
4. Application Services starts a database transaction.
5. For Google Drive analysis, Document Management persists/reuses document metadata. For user-provided text, no document record is created. Both sources persist the analysis record and its chunks.
6. Knowledge Management persists vocabulary, grammar, and their embeddings.
7. The transaction commits.
8. The pending analysis is removed from memory.

All persistence operations must be atomic.

If any operation fails:

- The transaction rolls back.
- The pending analysis returns to `PENDING_APPROVAL`.
- The user can retry approval or reject the analysis.

**Output**

On success, return:

- A successful approval status.
- The persisted `analysisId`.
- A summary of the saved data.

The persisted `analysisId` is different from the temporary `pendingAnalysisId`.

If the pending analysis does not exist or has already been processed, return an appropriate error.

### 4.4 `reject_analysis`

<badge>Direct</badge>

**Purpose**

Rejects a pending analysis, whether prepared from a Google Drive document or user-provided text, without persisting its proposed data.

**Input**

| Parameter           | Type   | Required | Description                        |
| ------------------- | ------ | -------- | ---------------------------------- |
| `pendingAnalysisId` | string | Yes      | Identifier of the pending analysis |

Example:

```json
{
  "pendingAnalysisId": "pending-123"
}
```

**Processing**

1. MCP Interface delegates the operation to Application Services.
2. Application Services locates and claims the pending analysis.
3. The operation transitions its state to `REJECTING`.
4. The pending analysis is removed from memory.
5. No database records are created for the rejected proposal.

**Output**

Return a successful rejection status.

If the pending analysis does not exist or is already being processed, return an appropriate error.

### 4.5 `get_settings`

<badge>Direct</badge>

**Purpose**

Retrieves the current application settings.

**Input**

No input parameters.

**Processing**

1. MCP Interface delegates to Application Services.
2. Application Services retrieves the current runtime settings.
3. The settings are returned to the caller.

**Output**

| Field                | Type    | Description                                |
| -------------------- | ------- | ------------------------------------------ |
| `activeLanguageId`   | integer | Identifier of the active learning language |
| `activeLanguageCode` | string  | Language code                              |
| `activeLanguageName` | string  | Language name                              |
| `activeAiProvider`   | string  | Active chat provider                       |

Example:

```json
{
  "activeLanguageId": 1,
  "activeLanguageCode": "de",
  "activeLanguageName": "German",
  "activeAiProvider": "GEMINI"
}
```

The default learning language is German, and the default chat provider is Gemini.

### 4.6 `change_active_language`

<badge>Direct</badge>

**Purpose**

Changes the active learning language.

**Input**

| Parameter    | Type    | Required | Description                   |
| ------------ | ------- | -------- | ----------------------------- |
| `languageId` | integer | Yes      | Supported language identifier |

Supported languages:

| ID  | Language |
| --- | -------- |
| 1   | German   |
| 2   | English  |

Example:

```json
{
  "languageId": 2
}
```

**Processing**

1. MCP Interface delegates to Application Services.
2. Application Services validates the requested language.
3. Settings Management persists the new setting.
4. After successful persistence, Application Services updates the runtime setting.

**Output**

Return the updated active language and a success status.

If the language is unsupported, return a validation error and leave the existing setting unchanged.

### 4.7 `change_active_ai_provider`

<badge color="success">Direct</badge>

**Purpose**

Changes the active chat provider used for subsequent AI requests.

**Input**

| Parameter  | Type   | Required | Description        |
| ---------- | ------ | -------- | ------------------ |
| `provider` | string | Yes      | Chat provider name |

Supported values:

- `GEMINI`
- `GROQ`

Example:

```json
{
  "provider": "GROQ"
}
```

**Processing**

1. MCP Interface delegates to Application Services.
2. Application Services validates the provider.
3. Settings Management persists the new provider selection.
4. After successful persistence, Application Services updates the runtime setting.
5. Subsequent AI requests use the selected provider.

An in-flight request continues using the immutable provider configuration snapshot captured when that request started.

Changing the chat provider does not change the embedding provider. Embeddings always use Gemini.

**Output**

Return the updated active provider and a success status.

If the provider is unsupported, return a validation error and leave the existing setting unchanged.

## 5. Document Analysis Approval Contract

Document analysis follows an explicit approval process.

The AI Agent must not save prepared document-analysis results directly.

### 5.1 Analysis preparation

When a user requests document analysis:

1. The AI Agent coordinates the workflow through Application Services.
2. Document Processing retrieves and prepares the requested content.
3. Document Analysis Workflow generates and validates the proposed structured data.
4. Application Services registers the prepared result in memory.
5. A unique `pendingAnalysisId` is returned to the caller.
6. The user receives a summary of the proposed vocabulary, grammar, and document analysis.

No document, analysis, chunk, vocabulary, or grammar records are persisted at this stage.

### 5.2 Approval

The user approves the proposal through `approve_analysis`.

The operation persists all approved data in one database transaction.

Only after a successful commit is the pending result removed.

### 5.3 Rejection

The user rejects the proposal through `reject_analysis`.

The pending result is removed without creating database records.

### 5.4 Pending identifier versus database identifier

These identifiers must not be confused:

| Identifier          | Purpose                                          | Lifetime                       |
| ------------------- | ------------------------------------------------ | ------------------------------ |
| `pendingAnalysisId` | Identifies a prepared analysis awaiting approval | Temporary, in-memory           |
| `analysisId`        | Identifies a persisted document-analysis record  | Persistent, database-generated |

The MCP approval and rejection tools accept `pendingAnalysisId`, not `analysisId`.

### 5.5 Pending analysis limitations

For the MVP:

- Pending analyses are stored in Java memory.
- They remain available until approved or rejected.
- No expiration timestamp or scheduled cleanup is implemented.
- Successful approval or rejection removes the pending result.
- Application restart loses all pending analyses.

The MCP client should treat an unavailable pending identifier as a request that can no longer be processed and inform the user accordingly.

## 6. Tool Naming and Schema Guidelines

MCP tool names must:

- Be descriptive and action-oriented.
- Use `snake_case`.
- Clearly represent the operation.
- Remain stable once published unless a deliberate interface change is required.

Input schemas must:

- Use explicit parameter names.
- Define appropriate types.
- Mark required fields correctly.
- Include concise descriptions.
- Reject unsupported values through application validation.

Output schemas should be predictable and structured where appropriate.

The AI Agent should receive clear descriptions for its internal tools so it can select them correctly.

MCP tool descriptions and Spring AI tool descriptions serve different audiences and should be maintained at their respective boundaries.

## 7. Error Handling

MCP operations should return clear, actionable errors without exposing internal implementation details.

Expected error categories include:

| Category                   | Example                                     |
| -------------------------- | ------------------------------------------- |
| Validation error           | Unsupported language or provider            |
| Not found                  | Document or pending analysis does not exist |
| Conflict                   | Pending analysis is already being approved  |
| External integration error | Google Drive authentication or API failure  |
| AI provider error          | Chat or embedding provider unavailable      |
| Persistence error          | Database transaction failed                 |
| Processing error           | Document extraction or analysis failed      |

Errors should identify the failed operation and explain whether the user can retry or needs to provide additional information.

Internal exceptions, credentials, stack traces, and sensitive provider details must not be exposed through MCP responses.

## 8. Security Considerations

- The Streamable HTTP endpoint is restricted to loopback. Requests with non-loopback Host values or non-local browser Origin values are rejected.
- The local endpoint does not authenticate local processes. Do not expose it remotely without adding appropriate authentication, authorization, and TLS.
- Google Drive credentials must not be returned through MCP tools.
- AI provider API keys must not be exposed in tool responses.
- Tool inputs must be validated before application operations execute.
- Error messages must not disclose sensitive implementation details.
- Document metadata and content should be returned only when required by the requested operation.

Multi-user authentication and authorization are outside the MVP scope.

## 9. Complete MCP Tool Catalogue

| Tool                        | Category     | Destination          |
| --------------------------- | ------------ | -------------------- |
| `process_request`           | Agent-driven | AI Agent             |
| `get_document_metadata`     | Direct       | Application Services |
| `approve_analysis`          | Direct       | Application Services |
| `reject_analysis`           | Direct       | Application Services |
| `get_settings`              | Direct       | Application Services |
| `change_active_language`    | Direct       | Application Services |
| `change_active_ai_provider` | Direct       | Application Services |

The AI Agent may use internal Spring AI tools to support the following workflows. These are not additional MCP tools.

## 10. Supported Application Workflows

The following catalogue defines the intended application capabilities for the MVP.

|   # | Workflow                                        | Interaction  |
| --: | ----------------------------------------------- | ------------ |
|   1 | Retrieve Google Drive document metadata         | Direct       |
|   2 | Analyse a document or selected lessons          | Agent-driven |
|   3 | Approve document analysis                       | Direct       |
|   4 | Reject document analysis                        | Direct       |
|   5 | Clarify document-analysis scope                 | Agent-driven |
|   6 | Add vocabulary                                  | Agent-driven |
|   7 | Update vocabulary                               | Agent-driven |
|   8 | Delete vocabulary                               | Agent-driven |
|   9 | Manage grammar CRUD operations                  | Agent-driven |
|  10 | Retrieve vocabulary using filters               | Agent-driven |
|  11 | Perform semantic vocabulary search              | Agent-driven |
|  12 | Perform semantic grammar search                 | Agent-driven |
|  13 | Retrieve textbook content                       | Agent-driven |
|  14 | Answer textbook questions using RAG             | Agent-driven |
|  15 | Answer general language questions               | Agent-driven |
|  16 | Combine textbook content with general knowledge | Agent-driven |
|  17 | Generate a paragraph using saved vocabulary     | Agent-driven |
|  18 | Generate exercises                              | Agent-driven |
|  19 | Generate grammar explanations with examples     | Agent-driven |
|  20 | Change active learning language                 | Direct       |
|  21 | Change active AI provider                       | Direct       |
|  22 | Retrieve application settings                   | Direct       |

The catalogue describes application workflows, not a requirement to expose one MCP tool per workflow. Agent-driven workflows are accessed through `process_request`.

## 11. Future Extensions

The following capabilities may be considered later but are not part of the MVP:

- Additional MCP resources.
- MCP prompts.
- Additional MCP clients.
- More direct MCP tools where a clear use case exists.
- Additional document-management operations.
- Persistent pending approvals.

New MCP tools should be introduced only when they provide a meaningful external capability that cannot be handled appropriately through the existing interface.
