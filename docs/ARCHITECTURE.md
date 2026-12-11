# LanguageMate — Architecture

## 1. Purpose

This document describes the software architecture of LanguageMate using the **C4 model**.

It defines the system boundaries, containers, logical components, their responsibilities, and the rules governing interactions between them.

The architecture aims to keep the application understandable and maintainable while avoiding unnecessary complexity for an MVP intended for a single local user.

## 2. Architecture Overview

LanguageMate is a local-first, AI-powered language-learning application.

It is implemented as a **modular monolith** using Java 25 and Spring Boot. The application exposes its capabilities through the Model Context Protocol (MCP) using Streamable HTTP, bound to loopback for local MCP clients.

The application integrates with:

- Google Drive for retrieving learning documents.
- Gemini and Groq for AI chat and language-processing tasks.
- Gemini for all embedding generation.
- PostgreSQL with pgvector for relational and semantic data storage.

The application contains one internal AI Agent. It does not use multiple agents, microservices, or a separate workflow engine.

### 2.1 Architectural principles

- **Modular monolith:** One Spring Boot application and one Maven module, organized by business responsibility.
- **Clear component responsibilities:** Each logical component owns a specific capability.
- **Application-level orchestration:** Application Services coordinate business operations and transactions.
- **AI-assisted interaction:** The AI Agent interprets user requests and selects appropriate application tools.
- **MCP as an interface:** MCP provides access to application capabilities without becoming a core business dependency.
- **Relational source of truth:** Structured information is stored relationally; vector embeddings support semantic retrieval.
- **Approval before persistence:** Proposed knowledge and document analyses are presented to the user before being saved.
- **Minimal infrastructure:** Avoid additional frameworks, abstractions, or distributed components unless actual requirements justify them.

## 3. Technology Stack

| Area                  | Technology                       |
| --------------------- | -------------------------------- |
| Language              | Java 25                          |
| Application framework | Spring Boot                      |
| AI integration        | Spring AI 2.0.2                  |
| AI interaction        | Spring AI ChatClient and `@Tool` |
| MCP transport         | Streamable HTTP                  |
| Chat providers        | Google Gemini and Groq           |
| Embedding provider    | Google GenAI                     |
| Embedding model       | `gemini-embedding-001`           |
| Embedding dimensions  | 3072                             |
| Database              | PostgreSQL                       |
| Vector search         | pgvector                         |
| Document source       | Google Drive                     |
| Database migrations   | Flyway                           |

The chat provider and embedding provider are independent. Changing the active chat provider does not change the embedding provider.

## 4. C4 Model

The architecture is documented at four C4 levels:

1. System Context — defines LanguageMate and its external actors and systems.
2. Container — describes the application and its database.
3. Component — describes the logical components inside the application.
4. Code — describes implementation-level packages and classes where useful.

Dynamic diagrams describe important runtime interactions, including document analysis, approval, and semantic retrieval.

### 4.1 Level 1 — System Context

**Primary person**

- Language learner: Interacts with LanguageMate through ChatGPT Desktop to manage vocabulary and grammar, analyse learning documents, ask questions, and generate learning material.

**Software systems**

- LanguageMate: The application that coordinates language-learning workflows and manages stored knowledge.
- ChatGPT Desktop: The initial MCP client through which the user interacts with LanguageMate.
- Google Drive: Stores the user's original learning documents.
- Google Gemini: Provides chat capabilities and generates embeddings.
- Groq: Provides an alternative chat provider.

MCP clients communicate with LanguageMate through Streamable HTTP at the local `/mcp` endpoint.

LanguageMate communicates directly with Google Drive, Gemini, Groq, and PostgreSQL as required by each workflow.

### 4.2 Level 2 — Container

LanguageMate consists of two primary runtime containers:

**LanguageMate Application**

A Java 25 Spring Boot application containing the MCP interface, AI Agent, Application Services, business components, integrations, and persistence adapters.

It is deployed and executed locally.

**PostgreSQL Database**

Stores application settings, document metadata, document analyses, document chunks, vocabulary, grammar, and their associated embeddings.

The database uses pgvector to support semantic similarity searches.

Google Drive, Gemini, and Groq are external systems, not containers deployed as part of LanguageMate.

### 4.3 Level 3 — Component

The LanguageMate application is divided into the following logical components.

| Component                    | Main responsibility                                       |
| ---------------------------- | --------------------------------------------------------- |
| MCP Interface                | Exposes application capabilities through MCP              |
| AI Agent                     | Interprets requests and coordinates intelligent workflows |
| Application Services         | Orchestrates application use cases and transactions       |
| Knowledge Management         | Manages vocabulary and grammar                            |
| Document Processing          | Retrieves, extracts, scopes, and chunks document content  |
| Document Management          | Manages document metadata, analyses, and chunks           |
| AI Provider Integration      | Integrates with chat and embedding providers              |
| Semantic Knowledge Retrieval | Performs vector-based semantic searches                   |
| Settings Management          | Manages persisted application settings                    |
| Google Drive Integration     | Communicates with Google Drive                            |
| Data Access                  | Implements persistence interfaces                         |

Document Analysis Workflow is a specialized workflow service within the application layer. It is not a separate top-level component.

## 5. Component Responsibilities

### 5.1 MCP Interface

Provides the external interface between MCP clients and LanguageMate.

Responsibilities:

- Expose MCP tools.
- Validate and map incoming tool arguments.
- Route agent-driven requests to the AI Agent.
- Route direct application operations to Application Services.
- Convert application results into MCP-compatible responses.

MCP tools are divided into two categories:

**Agent-driven operation**

- `process_request`

This operation sends a natural-language request to the AI Agent.

**Direct operations**

- `get_document_metadata`
- `approve_analysis`
- `reject_analysis`
- `get_settings`
- `change_active_language`
- `change_active_ai_provider`

Direct operations do not require AI Agent interpretation.

The MCP interface does not contain business logic or access repositories directly.

### 5.2 AI Agent

The AI Agent is responsible for interpreting natural-language requests and coordinating intelligent workflows.

It uses Spring AI's `ChatClient` and Spring AI tool-calling functionality.

Responsibilities:

- Understand the user's intent.
- Determine which application operation is needed.
- Select and invoke appropriate tools.
- Coordinate multi-step intelligent interactions.
- Generate user-facing responses.
- Request clarification when necessary.
- Explain when an operation requires user approval.

The AI Agent uses AI Provider Integration for model interaction and invokes application capabilities through registered Spring AI `@Tool` methods.

**Tool boundary**

Every registered `@Tool` method delegates to Application Services only.

The AI Agent must not:

- Access repositories directly.
- Call Knowledge Management, Document Management, or other business components directly.
- Implement persistence logic.
- Manage database transactions.
- Bypass Application Services to execute business operations.

Spring AI handles the tool-calling mechanism, including tool schemas and execution cycles. A custom tool registry or execution framework is not required for the MVP.

**Agent execution cycle**

1. Receive a natural-language request.
2. Send the request and relevant context to the configured chat model.
3. Receive a response or tool-call request.
4. Execute the selected `@Tool` method.
5. Return the tool result to the model.
6. Continue if another tool call is needed.
7. Return the final response.

The AI Agent does not persist conversation history. Request context is temporary and exists only while processing the current request.

### 5.3 Application Services

Application Services owns application-level orchestration.

It is the boundary between the AI Agent or direct MCP operations and the internal business components.

Responsibilities:

- Coordinate application use cases.
- Invoke the required business components.
- Coordinate document-analysis workflows.
- Manage pending approval operations.
- Coordinate saving approved results.
- Manage transaction boundaries.
- Perform application-level validation.
- Manage runtime application settings.
- Coordinate changes to the active learning language and chat provider.

Application Services does not own:

- Business repository implementations.
- Vector similarity algorithms.
- AI Agent reasoning.
- Workflow-specific prompts.
- Document extraction algorithms.

**Document Analysis Workflow**

Document Analysis Workflow is a specialized service within the application layer.

It owns document-analysis-specific responsibilities, including:

- Analysis prompts.
- Structured output definitions.
- Interpretation of AI-generated analysis results.
- Analysis-specific validation.

Application Services invokes this workflow and coordinates the wider document-analysis use case, including document processing, pending approval, and persistence.

This separation keeps document-analysis logic focused without introducing another top-level architectural component.

### 5.4 Knowledge Management

Manages structured language-learning knowledge.

Responsibilities:

- Create, retrieve, update, and delete vocabulary.
- Create, retrieve, update, and delete grammar records.
- Validate vocabulary and grammar data.
- Manage associated embedding records.
- Enforce domain-level uniqueness and consistency rules.

Vocabulary and grammar changes that require user approval are coordinated through Application Services.

Knowledge Management owns its repository interfaces. Data Access provides their implementations.

### 5.5 Document Processing

Responsible for preparing document content for analysis and retrieval.

Responsibilities:

- Retrieve document content through the `DocumentSource` abstraction.
- Extract text from supported file formats.
- Identify the requested lesson or page scope.
- Normalize and clean extracted text.
- Divide content into chunks.
- Assign page and lesson metadata to chunks.

Supported formats in the MVP:

- PDF containing extractable text.
- DOCX.
- TXT.

OCR and scanned-document processing are outside the MVP scope.

Document Processing does not:

- Generate AI analysis.
- Manage user approval.
- Persist document or analysis records.
- Own Google Drive API communication.

It uses the `DocumentSource` interface, which is implemented by Google Drive Integration.

### 5.6 Document Management

Manages document-related application data.

Responsibilities:

- Register and retrieve document metadata.
- Manage document-analysis records.
- Manage document chunks.
- Retrieve document and analysis information.
- Delete documents and their dependent analysis data.
- Provide repository interfaces for document persistence.

Document Management does not own the complete approval workflow. Application Services coordinates the approved save operation and its transaction.

### 5.7 AI Provider Integration

Provides a consistent integration boundary for AI model capabilities.

Responsibilities:

- Integrate with Gemini and Groq chat models.
- Provide chat completion and structured-output capabilities.
- Integrate with Gemini embedding generation.
- Apply the selected provider configuration.
- Handle provider-specific request and response differences.
- Translate provider errors into application-level errors where appropriate.

The component executes AI requests. It does not own workflow-specific prompts.

Prompt ownership belongs to the component or workflow that defines the relevant behavior:

- Agent system prompt → AI Agent.
- Document-analysis prompts → Document Analysis Workflow.
- Other workflow prompts → their respective workflow implementation.

**Chat provider selection**

Both Gemini and Groq are configured as available chat providers.

The active provider is persisted in application settings. Gemini is the default when no saved selection exists.

The `change_active_ai_provider` operation changes the active provider through Application Services.

Each request captures an immutable snapshot of its provider and model configuration when processing begins. A provider change affects subsequent requests, not requests already in progress.

**Embedding provider**

Gemini is the only embedding provider in the MVP.

Configuration:

```properties
spring.ai.model.embedding=google-genai
spring.ai.google.genai.embedding.text.model=gemini-embedding-001
```

Embedding generation always uses Gemini, independently of the active chat provider.

### 5.8 Semantic Knowledge Retrieval

Provides semantic search across stored language-learning knowledge.

Supported search targets:

- Vocabulary.
- Grammar.
- Document chunks.

Responsibilities:

- Generate or receive query embeddings.
- Perform vector similarity searches.
- Apply relevant relational filters.
- Return matching records with their associated metadata.

Semantic retrieval uses dedicated repository interfaces for vector searches.

It does not own vocabulary, grammar, or document lifecycle operations. Those remain the responsibility of Knowledge Management and Document Management.

Application Services coordinates semantic retrieval as part of the relevant use case.

### 5.9 Settings Management

Manages persisted application settings.

Settings include:

- Active learning language.
- Active chat provider.

Responsibilities:

- Retrieve settings.
- Persist setting changes.
- Provide the `SettingsRepository` interface.
- Support initialization of missing default settings.

Application Services manages runtime settings and coordinates changes with Settings Management.

### 5.10 Google Drive Integration

Provides access to Google Drive.

Responsibilities:

- Authenticate with Google Drive using OAuth2.
- Retrieve file metadata.
- Download document content when requested.
- Implement the `DocumentSource` interface.
- Handle Google Drive API errors and authentication failures.

Original documents remain in Google Drive. LanguageMate stores metadata rather than copies of the original files.

OAuth2 credentials and refresh tokens are stored locally outside the repository, in an application-specific directory such as:

```text
~/.languagemate/credentials/google-drive-token.json
```

The credential file must be excluded from version control and protected with appropriate file permissions.

The MVP does not store Google Drive OAuth tokens in PostgreSQL.

### 5.11 Data Access

Implements repository interfaces defined by the business components.

Responsibilities:

- Persist and retrieve relational data.
- Execute vector similarity queries.
- Implement database-specific operations.
- Map database records to application domain models.
- Apply database constraints and transaction support through the configured persistence infrastructure.

Technology includes PostgreSQL, pgvector, and the selected Spring persistence technologies.

Data Access does not own business workflows or application orchestration.

## 6. Component Dependencies and Boundaries

The following dependency rules must be maintained.

### 6.1 Main interaction flow

```text
MCP Interface
    |
    +---- Direct operations --------------------+
    |                                           |
    +---- process_request --> AI Agent          |
                                  |              |
                                  |              |
                             AI Provider        |
                             Integration        |
                                  |              |
                                  v              v
                           Spring AI @Tool  Application Services
                                                |
                                                |
                                    +-----------+-----------+
                                    |           |           |
                                    v           v           v
                                Knowledge   Document    Settings
                                Management   Management  Management
                                    |           |
                                    |           |
                                    v           v
                                Data Access / Persistence
```

The diagram is conceptual. Application Services invokes only the components required by each use case.

### 6.2 Dependency rules

1. MCP Interface routes agent-driven requests to AI Agent and direct operations to Application Services.
2. AI Agent uses AI Provider Integration for model interaction.
3. AI Agent invokes Application Services through Spring AI `@Tool` methods.
4. Every `@Tool` method delegates to Application Services only.
5. Application Services coordinates the internal business components.
6. Document Analysis Workflow is invoked by Application Services.
7. Document Processing accesses document sources through `DocumentSource`.
8. Google Drive Integration implements `DocumentSource`.
9. Document Processing does not depend on AI Provider Integration or Data Access.
10. Business components define their repository interfaces.
11. Data Access implements those interfaces.
12. AI Agent and Application Services do not access repositories directly.
13. Semantic Knowledge Retrieval owns its semantic-search repository interfaces, implemented by Data Access.
14. AI Provider Integration does not own application prompts or business workflows.

### 6.3 Repository ownership

| Component                    | Repository interfaces                                                                                            |
| ---------------------------- | ---------------------------------------------------------------------------------------------------------------- |
| Knowledge Management         | `VocabularyRepository`, `GrammarRepository`, `VocabularyEmbeddingRepository`, `GrammarEmbeddingRepository`       |
| Document Management          | `DocumentRepository`, `DocumentAnalysisRepository`, `DocumentChunkRepository`                                    |
| Settings Management          | `SettingsRepository`                                                                                             |
| Semantic Knowledge Retrieval | `VocabularySemanticSearchRepository`, `GrammarSemanticSearchRepository`, `DocumentChunkSemanticSearchRepository` |
| Data Access                  | Implements all repository interfaces                                                                             |

Repository ownership is based on business responsibility, not on whether a repository performs relational or vector operations.

## 7. Important Application Workflows

### 7.1 Document Analysis and Approval

Example request:

"Analyse lesson 2 of my German textbook and prepare its vocabulary and grammar."

The workflow is:

1. ChatGPT Desktop calls the `process_request` MCP tool.
2. MCP Interface forwards the request to AI Agent.
3. AI Agent interprets the request and selects the document-analysis workflow.
4. AI Agent invokes a registered Spring AI `@Tool` method.
5. The tool method delegates to Application Services.
6. Application Services invokes Document Processing.
7. Document Processing retrieves the requested document through `DocumentSource`.
8. The document content is extracted, normalized, scoped, and chunked.
9. Application Services invokes Document Analysis Workflow.
10. Document Analysis Workflow prepares the analysis prompts and structured output definitions.
11. It uses AI Provider Integration to generate vocabulary and grammar analysis.
12. Embeddings are generated through Gemini.
13. The workflow returns the prepared analysis result.
14. Application Services validates the result and registers it as a pending analysis in memory.
15. The pending result receives a temporary `pendingAnalysisId`.
16. AI Agent returns an `AWAITING_APPROVAL` result with a summary and the pending identifier.
17. The user reviews the proposed data and approves or rejects it.

**On approval**

1. ChatGPT Desktop calls `approve_analysis` with the `pendingAnalysisId`.
2. MCP Interface delegates to Application Services.
3. Application Services claims the pending analysis for approval.
4. Application Services starts a database transaction.
5. For Google Drive analyses, Document Management saves/reuses document metadata; for user-provided text, no `Document` is created. Both sources persist a `DocumentAnalysis` and its chunks.
6. Knowledge Management saves vocabulary, grammar, and their embeddings.
7. All changes are committed in one transaction.
8. After successful commit, the pending analysis is removed from memory.

If any persistence operation fails, the transaction rolls back. The pending analysis returns to the `PENDING_APPROVAL` state so the user can retry or reject it.

**On rejection**

1. ChatGPT Desktop calls `reject_analysis` with the `pendingAnalysisId`.
2. MCP Interface delegates to Application Services.
3. Application Services removes the pending analysis.
4. No document, analysis, chunk, vocabulary, or grammar records are persisted as a result of that rejected proposal.

**Important identifier distinction**

- `pendingAnalysisId` identifies a temporary analysis awaiting approval.
- `analysisId` identifies a persisted `document_analysis` database record.

A database `analysisId` is created only after the approved operation is successfully persisted.

### 7.2 Pending Analysis Lifecycle

Pending analysis data is stored in Java memory for the MVP.

It contains the prepared analysis result, source-specific metadata, chunks, vocabulary, grammar, embeddings, and processing state. Drive analyses carry Drive metadata and document scope; user-text analyses carry neither and do not create a `Document`.

The lifecycle is:

```text
PENDING_APPROVAL
       |
       +---- Approval ----> APPROVING
       |                       |
       |                       +---- Successful commit
       |                       |          |
       |                       |          v
       |                       |       COMPLETED
       |                       |          |
       |                       |       Removed
       |                       |
       |                       +---- Failure
       |                                  |
       |                         Restore PENDING_APPROVAL
       |
       +---- Rejection ----> REJECTING
                                  |
                                  v
                               REJECTED
                                  |
                               Removed
```

Only one approval or rejection operation may claim a pending analysis at a time.

Concurrent operations against an analysis that is already being processed must be rejected.

If approval fails, the pending result remains available for another attempt.

After successful approval or rejection, the pending result is removed.

Pending analyses do not have an expiration time. No scheduled cleanup or configurable timeout is required for the MVP.

**Known limitation:** Pending analyses exist only in memory. Restarting the application loses all pending analyses that have not yet been approved or rejected.

### 7.3 Document Metadata Retrieval

Metadata retrieval is separate from document content processing.

For a metadata-only request:

1. MCP Interface receives `get_document_metadata`.
2. Application Services invokes Google Drive Integration.
3. Google Drive Integration retrieves the requested file metadata.
4. The metadata is returned to the caller.

This operation does not download or extract document content, invoke the AI Agent, or create database records.

Content retrieval for document analysis is handled through Document Processing.

### 7.4 Semantic Knowledge Retrieval

For a semantic vocabulary, grammar, or document-content query:

1. The request reaches the relevant application operation.
2. Application Services invokes Semantic Knowledge Retrieval.
3. A query embedding is generated using Gemini when required.
4. Semantic Knowledge Retrieval executes a vector similarity search.
5. Relevant relational filters are applied.
6. Matching records and their metadata are returned.
7. Application Services uses the results in the requested workflow.
8. If the request is agent-driven, AI Agent generates the final response.

Relational data remains the source of truth. Embeddings are used to identify semantically relevant records.

## 8. Data and Persistence Architecture

PostgreSQL is the primary persistent storage system.

The database stores:

- Supported languages and word types.
- Vocabulary and vocabulary embeddings.
- Grammar and grammar embeddings.
- Google Drive document metadata.
- Document analyses.
- Document chunks and their embeddings.
- Application settings.

The vector dimension is 3072 for the MVP.

The embedding model is `gemini-embedding-001`.

### 8.1 Document deletion behavior

Deleting a document permanently deletes its associated document analyses and chunks through database cascade rules.

Vocabulary and grammar records are preserved.

Their optional `analysis_id` references are set to `NULL` when the referenced analysis is deleted. Their embedding records are preserved as well.

This allows independently useful language knowledge to remain available even after its source document is removed.

### 8.2 Transaction boundaries

Approval persistence is atomic.

The document analysis, document chunks, vocabulary, grammar, and associated embeddings must be saved within one transaction.

If any operation fails, all database changes from that approval attempt are rolled back.

Application Services owns this application-level transaction boundary.

## 9. Runtime Settings and Configuration

The application maintains runtime settings for:

- Active learning language.
- Active chat provider.

Default values:

| Setting                  | Default                    |
| ------------------------ | -------------------------- |
| Active learning language | German (`language_id = 1`) |
| Active chat provider     | Gemini                     |

English has `language_id = 2`.

Stable reference data, including supported languages and word types, is initialized through Flyway migrations.

On application startup:

1. Application Services loads persisted settings.
2. Missing settings are initialized with their defaults.
3. Existing settings are preserved.
4. Runtime settings are initialized from the resulting persisted values.

Changing the active provider or learning language updates the persisted setting and then updates the runtime setting.

Each request uses an immutable snapshot of the relevant runtime configuration. Changes made during an in-flight request affect only subsequent requests.

API keys and other secrets must be supplied through local configuration or environment variables and must not be committed to version control.

## 10. MCP Interaction Model

MCP is the initial external interaction mechanism.

The MVP uses:

- Streamable HTTP transport at `/mcp`, bound to `127.0.0.1` for local use.
- MCP tools.

MCP resources and prompts are not required for the MVP.

The application must not depend on ChatGPT Desktop-specific behavior. ChatGPT Desktop is the initial client, not part of the core application.

The internal Spring AI `@Tool` methods used by AI Agent are separate from MCP tools. They are application-level capabilities exposed to the AI model through Spring AI, not additional MCP endpoints.

## 11. Security and External Integrations

### 11.1 Google Drive

- Use OAuth2 authentication.
- Request only the permissions needed to read the user's documents.
- Keep OAuth credentials outside the source repository.
- Protect local token files with appropriate filesystem permissions.
- Handle token refresh, expiration, and revocation.

### 11.2 AI Providers

- Keep API keys outside source control.
- Handle provider errors and unavailable services.
- Do not expose credentials in tool responses or application logs.
- Use the configured provider for each request without allowing runtime changes to alter an in-flight request.

### 11.3 Local Application

LanguageMate is designed for one local user in the MVP.

The MCP HTTP server binds to loopback and rejects non-loopback Host values and non-local browser Origin values. This is a local access boundary, not client authentication; remote deployments must add appropriate authentication, authorization, and TLS before exposing the endpoint.

Multi-user authentication, authorization, and distributed deployment are outside the current scope.

## 12. Deployment Architecture

The MVP is deployed as one local Spring Boot application.

```text
MCP Client
       |
       | MCP Streamable HTTP (127.0.0.1:8080/mcp)
       |
       v
LanguageMate
(Java 25 / Spring Boot)
       |
       +---- Google Drive
       |
       +---- Gemini
       |
       +---- Groq
       |
       +---- PostgreSQL + pgvector
```

The application and database may run locally. Google Drive and AI providers are accessed over their respective APIs.

There is no requirement for Docker-based deployment, Kubernetes, microservices, or cloud hosting in the MVP. Docker may be used for local infrastructure where convenient.

## 13. Package Organization

The implementation uses one Maven module, with packages organized around the logical components.

Proposed package structure:

```text
com.fkhr.languagemate
├── mcp
├── agent
├── application
│   ├── service
│   ├── workflow
│   ├── pending
│   └── settings
├── knowledge
├── document
│   ├── processing
│   └── management
├── semantic
├── integration
│   ├── ai
│   └── googledrive
└── infrastructure
    └── persistence
```

The structure is an implementation guide rather than a requirement to create a class or package for every responsibility immediately.

Classes and abstractions should be introduced only when they support a real responsibility or improve separation of concerns. Existing implementation should be inspected before introducing new abstractions or dependencies.

## 14. Architectural Decisions and MVP Constraints

The following decisions define the current architecture:

| Area                        | Decision                    |
| --------------------------- | --------------------------- |
| Application style           | Modular monolith            |
| Maven structure             | Single module               |
| Java version                | Java 25                     |
| Spring AI                   | 2.0.2                       |
| MCP transport               | Streamable HTTP, loopback   |
| AI Agent                    | One internal agent          |
| Chat providers              | Gemini and Groq             |
| Default chat provider       | Gemini                      |
| Embedding provider          | Gemini only                 |
| Embedding model             | `gemini-embedding-001`      |
| Embedding dimensions        | 3072                        |
| Database                    | PostgreSQL + pgvector       |
| Document source             | Google Drive                |
| Original document storage   | Remains in Google Drive     |
| Document formats            | Text PDF, DOCX, TXT         |
| OCR                         | Out of scope                |
| Conversation history        | Not persisted               |
| Pending approval storage    | In-memory                   |
| Pending analysis expiration | None                        |
| Approval persistence        | Single database transaction |
| User model                  | Single local user           |

The architecture intentionally avoids:

- Microservices.
- Multiple AI agents.
- A custom tool execution framework.
- A separate workflow engine.
- Persistent conversation history.
- Persistent pending approval storage.
- OCR and scanned-document processing.
- Multi-user authentication.
- Unnecessary abstractions and infrastructure.

These constraints can be revisited when actual requirements justify changing them.

## 15. Architecture Evolution

The architecture should evolve incrementally.

Potential future improvements may include:

- Additional document formats and OCR.
- More AI providers or embedding models.
- Persistent pending approvals.
- Additional MCP clients or interfaces.
- More advanced retrieval and ranking strategies.
- Multi-user support.

These are not MVP requirements and should not introduce complexity into the initial implementation.
