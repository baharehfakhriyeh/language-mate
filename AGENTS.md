# AGENTS.md

# LanguageMate — Agent Development Guide

## 1. Project Overview

LanguageMate is a local-first, single-user AI-powered language-learning application.

The application connects to ChatGPT Desktop through an MCP server using STDIO. It helps the user analyse learning documents, manage vocabulary and grammar, retrieve saved knowledge, answer language-learning questions, and generate learning material.

Original learning documents remain in Google Drive. LanguageMate stores document metadata and approved learning data in PostgreSQL.

The MVP is a modular monolith implemented as a single Spring Boot application and a single Maven module.

### Technology Stack

- Java 25
- Spring Boot
- Spring AI 2.0.2
- Maven
- PostgreSQL
- pgvector
- Flyway
- MCP over STDIO
- Google Drive API with OAuth2
- Gemini and Groq for chat
- Gemini for embeddings

### AI Configuration

Chat providers:

- Gemini
- Groq

Default chat provider: Gemini.

The active chat provider is persisted in application settings. The user can change it through the MCP interface.

Embedding provider:

- Google GenAI

Embedding model:

- `gemini-embedding-001`

Embedding dimensions:

- 3072

Embeddings always use Gemini, regardless of the selected chat provider.

The application does not persist conversation history.

---

## 2. General Development Principles

### 2.1 Follow the documented architecture

The following documents define the project's requirements, architecture, database design, AI behavior, MCP interface, and implementation roadmap:

- `README.md`
- `docs/REQUIREMENTS.md`
- `docs/ARCHITECTURE.md`
- `docs/DATABASE_DESIGN.md`
- `docs/AI_AND_RAG.md`
- `docs/MCP_DESIGN.md`
- `docs/IMPLEMENTATION_PLAN.md`

Read the relevant documentation before implementing a feature.

Do not independently redesign established architectural decisions.

If implementation reveals a genuine architectural problem, explain it and discuss it before changing the design.

### 2.2 Keep the application simple

- Use a modular monolith.
- Keep one Spring Boot application and one Maven module.
- Organize packages by business responsibility.
- Avoid microservices.
- Do not introduce multiple AI agents.
- Do not introduce workflow engines or custom frameworks without a concrete need.
- Prefer straightforward Spring and Spring AI functionality.
- Avoid unnecessary abstractions, interfaces, dependencies, and boilerplate.

### 2.3 Inspect before introducing new code

Before introducing a new class, interface, package, abstraction, or dependency:

1. Inspect the existing implementation.
2. Check whether the required functionality already exists.
3. Review the architecture and relevant documentation.
4. Reuse existing functionality when appropriate.
5. Introduce something new only when there is a concrete reason.

Do not duplicate existing functionality or create abstractions speculatively.

### 2.4 Keep responsibilities clear

Each component must remain within its documented responsibility.

Avoid:

- Business logic in controllers or MCP tool definitions.
- Repository access from the AI Agent.
- Database access from the Document Processing component.
- AI analysis inside Document Processing.
- Workflow prompts inside AI Provider Integration.
- Persistence orchestration inside the AI Agent.

---

## 3. Architecture and Component Responsibilities

LanguageMate contains the following main components.

### 3.1 MCP Interface

- Exposes MCP tools to ChatGPT Desktop.
- Validates and maps tool arguments.
- Routes agent-driven requests to the AI Agent.
- Routes direct operations to Application Services.
- Does not implement business workflows.

### 3.2 AI Agent

- Interprets natural-language requests.
- Determines which application functionality is required.
- Invokes internal Spring AI tools.
- Handles clarification and communicates workflow outcomes.
- Uses AI Provider Integration for reasoning and response generation.

The AI Agent must not:

- Access repositories directly.
- Call business-management components directly.
- Perform persistence operations.
- Own document-analysis workflow prompts.

The AI Agent invokes application functionality through Spring AI `@Tool` methods.

Every internal `@Tool` method must delegate only to Application Services.

### 3.3 Application Services

Application Services owns application-level orchestration.

Responsibilities include:

- Coordinating business components.
- Managing application use cases.
- Owning transaction boundaries.
- Managing in-memory pending operations.
- Coordinating approval and rejection.
- Managing request-level application behavior.
- Providing application functionality to the AI Agent through internal tools.

Application Services must not access repositories directly.

### 3.4 Document Analysis Workflow

Document Analysis Workflow is a specialized workflow service inside the application layer.

It is not a separate top-level architectural component.

Responsibilities include:

- Preparing document-analysis requests.
- Managing document-analysis prompts.
- Requesting structured AI output.
- Interpreting and validating analysis results.
- Coordinating document-analysis processing.

It does not own approval or persistence orchestration.

Application Services coordinates the approval and persistence lifecycle.

### 3.5 Knowledge Management

Responsibilities include:

- Vocabulary management.
- Grammar management.
- Knowledge validation.
- Vocabulary and grammar persistence through owned repository interfaces.
- Embedding lifecycle coordination.

Repository interfaces owned by this component include:

- `VocabularyRepository`
- `GrammarRepository`
- `VocabularyEmbeddingRepository`
- `GrammarEmbeddingRepository`

### 3.6 Document Processing

Responsibilities include:

- Retrieving document content through `DocumentSource`.
- Extracting text from supported file formats.
- Determining document scope.
- Normalizing extracted text.
- Splitting content into chunks.
- Assigning page and lesson metadata.

Supported formats:

- PDF containing extractable text.
- DOCX.
- TXT.

OCR and scanned-document processing are outside the MVP scope.

Document Processing must not:

- Persist data.
- Perform AI analysis.
- Manage approval.
- Depend on AI Provider Integration.

It uses the `DocumentSource` abstraction, implemented by Google Drive Integration.

### 3.7 Document Management

Responsibilities include:

- Document metadata.
- Document analysis records.
- Document chunks.
- Persistence interfaces for document-related data.

Repository interfaces owned by this component include:

- `DocumentRepository`
- `DocumentAnalysisRepository`
- `DocumentChunkRepository`

Document Management does not own high-level application approval orchestration.

### 3.8 Semantic Knowledge Retrieval

Responsibilities include semantic search over:

- Vocabulary.
- Grammar.
- Document chunks.

It combines vector similarity with relational filtering.

It owns the following semantic-search repository interfaces:

- `VocabularySemanticSearchRepository`
- `GrammarSemanticSearchRepository`
- `DocumentChunkSemanticSearchRepository`

### 3.9 Settings Management

Responsibilities include:

- Application settings.
- Active learning language.
- Active chat provider.
- Settings persistence abstraction.

It owns `SettingsRepository`.

Application Services coordinates application-level settings operations.

### 3.10 AI Provider Integration

Responsibilities include:

- Gemini chat integration.
- Groq chat integration.
- Gemini embedding integration.
- Provider-specific configuration.
- AI request execution.

AI Provider Integration must not own workflow prompts.

Prompts belong to the component or workflow that defines the required AI behavior.

The selected chat provider must not affect embedding generation.

### 3.11 Google Drive Integration

Responsibilities include:

- Google Drive API communication.
- OAuth2 authentication.
- Retrieving file metadata.
- Retrieving document content.
- Implementing `DocumentSource`.

OAuth2 refresh-token storage must be outside the repository, in an application-specific local directory, for example:

`~/.languagemate/credentials/google-drive-token.json`

Credentials must never be committed to Git and must be protected with appropriate file permissions.

### 3.12 Data Access

Data Access implements repository interfaces owned by the business components.

It contains database-specific persistence implementations.

It must not become the owner of business logic.

---

## 4. Dependency Rules

Respect the following dependency rules:

1. MCP Interface routes `process_request` to the AI Agent.
2. Direct MCP operations route to Application Services.
3. The AI Agent invokes Application Services through Spring AI `@Tool` methods.
4. Internal `@Tool` methods delegate only to Application Services.
5. The AI Agent must not access repositories or business-management components directly.
6. Application Services coordinates business components.
7. Business components own their repository interfaces.
8. Data Access implements those repository interfaces.
9. Document Processing depends on `DocumentSource`, not directly on Google Drive Integration.
10. Google Drive Integration implements `DocumentSource`.
11. Document Processing must not depend on AI Provider Integration or Data Access.
12. Semantic Knowledge Retrieval owns its semantic-search repository interfaces.
13. AI Provider Integration executes AI requests but does not own workflow prompts.

Keep dependencies consistent with the component boundaries defined in `docs/ARCHITECTURE.md`.

---

## 5. AI and Spring AI Guidelines

### 5.1 Spring AI

Use Spring AI 2.0.2.

Prefer its existing capabilities for:

- Chat interactions.
- Tool calling.
- Structured output.
- Embedding generation.
- Model integration.

Do not build custom tool registries, schema engines, agent frameworks, or execution frameworks when Spring AI already provides the required functionality.

### 5.2 Prompt ownership

Prompts belong to the component or workflow that owns the behavior.

Examples:

- The Agent system prompt belongs to AI Agent.
- Document-analysis prompts belong to Document Analysis Workflow.
- Other workflow prompts belong to their corresponding workflows.

AI Provider Integration executes AI requests and does not define business-specific prompts.

### 5.3 Chat provider selection

Supported chat providers:

- `GEMINI`
- `GROQ`

The default is `GEMINI`.

The selected provider is persisted in application settings.

The MCP tool `change_active_ai_provider` changes the active provider.

A request must capture an immutable provider/model configuration snapshot at its start.

A provider change affects subsequent requests, not requests already in progress.

Both configured provider integrations may be initialized at application startup. The appropriate configured model is selected for each request.

### 5.4 Embeddings

Use Google GenAI with:

`spring.ai.model.embedding=google-genai`

`spring.ai.google.genai.embedding.text.model=gemini-embedding-001`

Embedding dimensions are 3072.

Use this embedding configuration for vocabulary, grammar, and document chunks.

Do not silently change the embedding model or dimensions.

Changing the embedding model or dimensions requires re-embedding affected records and updating the corresponding database vector columns and indexes.

---

## 6. Database and Persistence Rules

Use PostgreSQL with pgvector.

Use Flyway for database migrations and stable reference data.

### 6.1 Default reference data

Language IDs are fixed:

- German: `language_id = 1`
- English: `language_id = 2`

German is the default active learning language.

Gemini is the default active chat provider.

Initialize missing application settings without overwriting existing saved settings.

### 6.2 Data ownership

Relational database records are the source of truth.

Embeddings support semantic retrieval and must remain consistent with their corresponding knowledge records.

Use repository interfaces owned by the appropriate business components. Data Access implements them.

### 6.3 Uniqueness and validation

Vocabulary uniqueness:

`(language_id, normalized_word, word_type_id)`

`word_type_id` is mandatory.

Grammar uniqueness:

`(language_id, normalized_title)`

Enforce important data-integrity rules at both application and database levels where appropriate.

### 6.4 Transactions

Approved document-analysis persistence must be atomic.

The following data must be persisted together:

- Document metadata.
- Document analysis.
- Document chunks.
- Vocabulary.
- Grammar.
- Required embeddings.

If any required operation fails, roll back the entire transaction.

Never leave a partially persisted approved analysis.

### 6.5 Document deletion

Deleting a document cascades to its analyses and chunks.

Vocabulary and grammar records must be preserved.

Their `analysis_id` references must be set to `NULL` when the associated analysis is deleted.

Their embeddings must also be preserved.

Use the foreign-key behavior documented in `docs/DATABASE_DESIGN.md`.

---

## 7. Document Analysis and Approval

### 7.1 Document analysis scope

Support:

- Whole-document analysis.
- Selected lesson analysis.
- Selected page-range analysis.

Do not silently broaden the requested scope.

If requested page numbers are unavailable, ask the user before falling back to whole-document analysis.

Lesson numbers are numeric values only.

Use `NULL` when lesson metadata is unknown.

### 7.2 Document metadata

Store Google Drive metadata, not the original document file.

A document record is created only after successful user approval and persistence.

Failed analysis attempts must not create document or analysis records.

A document may have multiple analyses.

If the same Drive file and same lesson/page scope have already been analysed, inform the user and ask before creating another analysis.

Never overwrite or update an existing analysis as part of a new analysis request.

### 7.3 Approval

Show extracted and structured results to the user before saving them.

Document-analysis results remain in memory while awaiting approval.

No document, analysis, chunk, vocabulary, grammar, or embedding records are persisted before approval.

Direct prompt-created knowledge and modifications or deletions of existing knowledge also require approval before database changes.

Do not invent a generic approval framework. Implement approval workflows according to the actual operations required.

### 7.4 Pending analysis identifiers

Keep these identifiers distinct:

- `pendingAnalysisId`: temporary in-memory identifier for an analysis awaiting approval.
- `analysisId`: persisted database identifier generated only after successful approval and persistence.

Never use one in place of the other.

### 7.5 Pending analysis lifecycle

Pending analyses are stored in Java memory.

They:

- Have no expiration timeout.
- Are not automatically cleaned up by a scheduled job.
- Are lost when the application restarts.
- Are removed after successful approval or rejection.

Use concurrency protection for state transitions:

`PENDING_APPROVAL → APPROVING → COMPLETED`

After a successful transaction, remove the pending item.

If approval fails and the transaction rolls back, restore the pending state to `PENDING_APPROVAL`.

Do not remove a pending item while it is being processed.

Rejection removes the pending item without creating database records.

---

## 8. Semantic Retrieval and RAG

Semantic retrieval must combine vector similarity with appropriate relational filters.

Support retrieval over:

- Vocabulary.
- Grammar.
- Document chunks.

Use the configured Gemini embedding model.

Do not persist conversation history or introduce conversation-memory infrastructure in the MVP.

Retrieved context is transient and specific to the current request.

Keep retrieval logic within Semantic Knowledge Retrieval and workflow orchestration within the appropriate application workflow.

---

## 9. Settings Management

Persist application settings using the settings key-value table.

Required settings include:

- Active learning language.
- Active chat provider.

Defaults:

- German (`language_id = 1`).
- Gemini (`GEMINI`).

Initialize missing defaults without overwriting existing user selections.

Model names and provider-specific configuration belong in application configuration, not in user-editable database settings.

Each request uses an immutable configuration snapshot.

---

## 10. MCP Interface

Use MCP over STDIO.

The documented external MCP tools are:

- `process_request`
- `get_document_metadata`
- `approve_analysis`
- `reject_analysis`
- `get_settings`
- `change_active_language`
- `change_active_ai_provider`

Follow `docs/MCP_DESIGN.md` for tool contracts and argument definitions.

MCP tools are external interfaces.

Internal Spring AI `@Tool` methods are separate application-facing tools used by the AI Agent.

Do not confuse the two.

External direct-operation tools delegate to Application Services.

Internal Spring AI `@Tool` methods also delegate only to Application Services.

Do not put business logic or repository access in tool methods.

---

## 11. MVP Scope Control

Do not introduce the following unless explicitly approved as a future feature:

- Multiple AI agents.
- Microservices.
- Conversation-history persistence.
- Persisted exercise history.
- Learning performance tracking.
- Categories or tags.
- OCR or scanned-document processing.
- A generic workflow engine.
- Unnecessary abstraction frameworks.

Exercises are generated on request and are not persisted in the MVP.

Keep the implementation aligned with `docs/REQUIREMENTS.md`.

---

## 12. Testing and Code Quality

Write tests appropriate to the implemented functionality.

Prefer focused unit tests for business logic and integration tests for interactions with databases, external services, and Spring components.

Test important success and failure scenarios.

In particular:

- Verify transaction rollback for failed approval.
- Verify repository and database constraints.
- Verify provider selection and configuration snapshots.
- Verify document scope handling.
- Verify pending approval state transitions.
- Verify semantic retrieval filters.
- Verify MCP tool delegation.

Do not claim tests pass unless they have actually been executed.

Do not weaken or remove existing tests merely to make the build pass.

Keep code readable, maintainable, and consistent with the existing project style.

---

## 13. Development Workflow and Collaboration Rules

These rules govern all implementation work performed by Codex.

### 13.1 Follow the approved implementation plan and WBS

- Follow `docs/IMPLEMENTATION_PLAN.md` and the WBS approved by the user for the current phase.
- Implement only the task explicitly assigned by the user.
- Do not start subsequent tasks automatically.
- Do not implement functionality belonging to future phases unless it is an explicitly approved dependency of the assigned task.
- Do not independently change established architectural decisions.
- Treat the user's approval of a WBS as approval of its task breakdown, not automatic approval to implement every task.

### WBS file management

- Store phase-specific WBS documents in `docs/wbs/`.
- Use the naming convention `PHASE_XX_PHASE_NAME.md`.
- Create a WBS file for a phase only when that phase is about to begin. Do not create empty WBS files for future phases.
- After the user approves a WBS, save the approved version in its corresponding file.
- Treat the approved WBS file as the implementation task source of truth for that phase.
- Update task statuses as implementation progresses, while preserving the approved task breakdown.
- Do not silently add, remove, or redefine approved tasks. Discuss proposed scope changes with the user first.
- Use the following task statuses:
  - `Not Started`
  - `In Progress`
  - `Blocked`
  - `Completed`
- Mark a task as `Completed` only after its acceptance criteria have been met and the user has reviewed and accepted the implementation.
- Record relevant implementation discoveries, decisions, and deviations in the phase's WBS file.
- Keep `docs/IMPLEMENTATION_PLAN.md` as the high-level project roadmap. Do not use it as a substitute for detailed phase WBS files.

### 13.2 Before implementation

Before writing or modifying code:

1. Read the relevant project instructions and documentation.
2. Inspect the existing implementation and identify reusable classes, methods, configurations, and tests.
3. Explain your understanding of the assigned task.
4. Identify the files you expect to create or modify.
5. Describe the proposed implementation approach.
6. Explain important technical decisions and their reasoning.
7. Identify dependencies, risks, and potential impacts on existing functionality.
8. Ask the user for a decision if an important requirement or technical choice is genuinely unclear.

Wait for the user's approval before starting implementation.

Do not modify files during this planning and approval step.

### 13.3 Implementation principles

- Follow the existing architecture and package structure.
- Prefer simple, maintainable solutions.
- Avoid unnecessary abstractions, interfaces, classes, dependencies, and frameworks.
- Do not duplicate existing functionality.
- Do not introduce speculative functionality.
- Follow Java 25 and the documented technology versions.
- Write production-quality code rather than temporary shortcuts.
- Handle errors explicitly and appropriately.
- Keep changes focused on the assigned task.
- Preserve existing functionality unless the task explicitly requires a change.
- Do not perform unrelated refactoring.
- Do not commit or push changes unless the user explicitly asks.

### 13.4 Testing and quality assurance

- Write appropriate unit and integration tests for the implemented functionality.
- Test important success and failure scenarios.
- Run relevant tests and the Maven build after implementation.
- Do not claim that tests pass unless they were actually executed.
- Never disable or weaken existing tests simply to make the build pass.
- Report tests that could not be executed and explain why.
- Report known failures honestly, even if they are unrelated to the assigned task.

### 13.5 User participation and learning

The user wants to participate actively in implementation, particularly in AI-related functionality.

Act as both an implementation assistant and a technical learning partner.

- Explain important Spring, Spring Boot, Spring AI, Java, database, and architectural concepts when relevant.
- Explain why an implementation approach is appropriate.
- For AI-related functionality, explain the underlying concepts and relevant Spring AI APIs.
- Explain model behavior, prompts, structured outputs, tool calling, embeddings, and retrieval when applicable.
- Involve the user in important technical decisions rather than making assumptions.
- When useful, suggest small experiments that help the user understand the technology.
- Do not overwhelm the user with explanations of routine Java syntax or obvious implementation details.
- Be honest about technical limitations and trade-offs.

For tasks involving AI functionality, do not automatically implement everything without involving the user. Identify opportunities for pair programming, experimentation, and hands-on implementation.

If the user explicitly asks to implement a task themselves, act as a pair programmer and mentor:

1. Explain the concepts and technologies needed.
2. Break the work into small logical coding steps.
3. Explain each step before the user implements it.
4. Let the user write the code.
5. Review the user's implementation and explain mistakes or improvements.
6. Give hints before providing complete solutions when the user is stuck.
7. Help write and run tests.
8. Move to the next step only after the user is ready.

### 13.6 Completion report

After completing each assigned task, provide a clear report containing:

1. What was implemented.
2. Files created or modified.
3. Important implementation decisions and their reasoning.
4. Tests performed and their actual results.
5. Maven build results.
6. Acceptance criteria status.
7. Outstanding issues, limitations, or follow-up work.
8. What the user should review or understand.
9. The next WBS task, without implementing it.

Do not claim that a task is complete if its acceptance criteria have not been met.

### 13.7 Documentation changes

- Update documentation only when implementation requires a genuine correction or clarification.
- Do not modify architecture or requirements documents merely to describe routine implementation details that do not change established decisions.
- Do not silently change documented decisions.
- Explain proposed documentation changes and their reasons when they affect established requirements or architecture.
- Keep implementation documentation consistent with the actual code.

### 13.8 Scope and approval

The user controls task assignment and approval.

Do not:

- Start implementation before approval of the proposed approach.
- Start another WBS task automatically.
- Expand the assigned scope without permission.
- Introduce new architectural components or frameworks without a concrete need and discussion.
- Commit or push code without explicit authorization.

If an unexpected issue blocks implementation, explain the issue and propose a focused solution instead of silently changing scope.

---

## 14. Documentation References

Before implementing a feature, consult the relevant documents:

| Document                      | Purpose                                            |
| ----------------------------- | -------------------------------------------------- |
| `README.md`                   | Project introduction and overview                  |
| `docs/REQUIREMENTS.md`        | Functional and non-functional requirements         |
| `docs/ARCHITECTURE.md`        | Architecture, components, and dependency rules     |
| `docs/DATABASE_DESIGN.md`     | Database schema and persistence rules              |
| `docs/AI_AND_RAG.md`          | AI integration, prompts, embeddings, and retrieval |
| `docs/MCP_DESIGN.md`          | MCP tools and their contracts                      |
| `docs/IMPLEMENTATION_PLAN.md` | Implementation phases and order                    |

This file provides persistent development guidance. If a specific task requires clarification, follow the user's latest explicit instructions while preserving established project decisions unless the user approves a change.
