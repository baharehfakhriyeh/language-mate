# AGENTS.md

# LanguageMate — Agent Development Guide

## 1. Project Overview

LanguageMate is a local-first, single-user AI-powered language-learning application.

It exposes an MCP server over Streamable HTTP on loopback for local clients. It supports document analysis, vocabulary and grammar management, semantic knowledge retrieval, language-learning questions, and learning material generation.

Original learning documents remain in Google Drive. LanguageMate stores document metadata and approved learning data in PostgreSQL.

The MVP is a modular monolith implemented as one Spring Boot application and one Maven module.

### Technology Stack

- Java 25
- Spring Boot
- Spring AI 2.0.2
- Maven
- PostgreSQL with pgvector
- Flyway
- MCP Streamable HTTP
- Google Drive API with OAuth2
- Gemini and Groq for chat
- Gemini for embeddings

### AI Configuration

- Supported chat providers: Gemini and Groq.
- Default chat provider: Gemini.
- Active chat provider is persisted in application settings and can be changed through MCP.
- Embedding provider: Google GenAI.
- Embedding model: `gemini-embedding-001`.
- Embedding dimensions: 3072.
- Embeddings always use Gemini, regardless of the selected chat provider.

Conversation history is not persisted.

---

## 2. Project Documentation and Sources of Truth

The following documents define the detailed requirements and technical design:

| Document | Responsibility |
|---|---|
| `README.md` | Project introduction |
| `docs/REQUIREMENTS.md` | Functional and non-functional requirements |
| `docs/ARCHITECTURE.md` | Components, responsibilities, and dependencies |
| `docs/DATABASE_DESIGN.md` | Database schema and persistence rules |
| `docs/AI_AND_RAG.md` | AI integration, prompts, embeddings, and retrieval |
| `docs/MCP_DESIGN.md` | External MCP tools and contracts |
| `docs/IMPLEMENTATION_PLAN.md` | Implementation phases and roadmap |
| `docs/wbs/` | Approved phase-specific WBS documents |

Follow the relevant documentation when implementing a task.

Do not read or reproduce entire documents unnecessarily. Inspect only relevant sections and expand the scope when dependencies require it.

`AGENTS.md` provides permanent development and collaboration rules. Detailed technical specifications belong in their respective documents.

If implementation reveals a genuine problem with an established decision, explain the issue and discuss it with the user before changing the design.

The user's latest explicit decisions take precedence over older project documentation. Update affected documentation when an approved decision changes.

---

## 3. General Development Principles

- Follow the documented modular-monolith architecture.
- Keep one Spring Boot application and one Maven module.
- Use Java 25 and the documented technology versions.
- Organize packages by business responsibility.
- Prefer straightforward Spring and Spring AI functionality.
- Avoid unnecessary abstractions, interfaces, dependencies, frameworks, and boilerplate.
- Reuse existing functionality where appropriate.
- Do not duplicate functionality or introduce speculative features.
- Do not perform unrelated refactoring.
- Preserve existing behavior unless the assigned task requires a change.
- Do not independently redesign established architectural decisions.

Before introducing a new class, interface, abstraction, package, or dependency, inspect the existing implementation and relevant documentation to establish that it is necessary.

---

## 4. Architecture and Dependency Rules

Follow `docs/ARCHITECTURE.md` for detailed component responsibilities and boundaries.

The following rules are mandatory.

### MCP Interface

- Exposes external MCP tools to ChatGPT Desktop.
- Validates and maps tool arguments.
- Routes `process_request` to the AI Agent.
- Routes direct operations to Application Services.
- Does not implement business workflows.

### AI Agent

- Interprets natural-language requests.
- Determines the required application functionality.
- Invokes internal Spring AI `@Tool` methods.
- Handles clarification and communicates workflow outcomes.
- Uses AI Provider Integration for reasoning and response generation.

The AI Agent must never:
- Access repositories directly.
- Call business-management components directly.
- Perform persistence operations.
- Own document-analysis workflow prompts.

Every internal Spring AI `@Tool` method must delegate only to Application Services.

### Application Services

Owns application-level use-case orchestration.

Responsibilities include:
- Coordinating business components.
- Managing application workflows.
- Owning transaction boundaries.
- Managing in-memory pending operations.
- Coordinating approval and rejection.
- Providing application functionality to the AI Agent through internal tools.

Application Services must not access repositories directly.

### Business Components

The main business components are:

- Document Analysis Workflow
- Knowledge Management
- Document Processing
- Document Management
- Semantic Knowledge Retrieval
- Settings Management

Each component owns its documented responsibilities and repository interfaces.

### Document Analysis Workflow

A specialized workflow service inside the application layer, not a separate top-level architectural component.

It owns document-analysis preparation, prompts, structured AI output, result interpretation, and validation.

Application Services owns approval and persistence orchestration.

### Document Processing

Owns document retrieval through `DocumentSource`, text extraction, scope determination, normalization, chunking, and page/lesson metadata.

Supported formats:
- Text-based PDF.
- DOCX.
- TXT.

OCR and scanned-document processing are outside MVP scope.

Document Processing must not persist data, perform AI analysis, manage approval, or depend on AI Provider Integration.

### Document Management

Owns document metadata, analyses, chunks, and their persistence interfaces.

### Knowledge Management

Owns vocabulary and grammar management, validation, persistence interfaces, and embedding lifecycle coordination.

### Semantic Knowledge Retrieval

Owns semantic retrieval over vocabulary, grammar, and document chunks. It combines vector similarity with relational filtering.

### Settings Management

Owns application settings and the `SettingsRepository` abstraction.

### AI Provider Integration

Owns Gemini and Groq chat integrations, Gemini embedding integration, provider configuration, and AI request execution.

It must not own workflow prompts.

### Google Drive Integration

Owns Google Drive API communication, OAuth2 authentication, file metadata/content retrieval, and the `DocumentSource` implementation.

OAuth2 refresh tokens must be stored outside the repository in an application-specific local directory, for example:

`~/.languagemate/credentials/google-drive-token.json`

Credentials must never be committed to Git and must have appropriate file permissions.

### Data Access

Implements repository interfaces owned by business components. It contains database-specific persistence implementations, not business logic.

### Dependency Rules

1. MCP Interface routes agent-driven requests to AI Agent and direct operations to Application Services.
2. AI Agent invokes application functionality only through internal Spring AI `@Tool` methods.
3. Internal `@Tool` methods delegate only to Application Services.
4. Application Services coordinates business components.
5. Business components own their repository interfaces.
6. Data Access implements those interfaces.
7. Document Processing depends on `DocumentSource`, not directly on Google Drive Integration.
8. Google Drive Integration implements `DocumentSource`.
9. Document Processing must not depend on AI Provider Integration or Data Access.
10. Semantic Knowledge Retrieval owns its semantic-search repository interfaces.
11. AI Provider Integration executes AI requests but does not own workflow prompts.

---

## 5. AI and Spring AI Rules

Use Spring AI 2.0.2.

Prefer its existing capabilities for chat interactions, tool calling, structured output, embedding generation, and model integration.

Do not build custom tool registries, schema engines, agent frameworks, or execution frameworks when Spring AI already provides the required functionality.

### Prompt Ownership

Prompts belong to the component or workflow that defines the required behavior.

Examples:
- Agent system prompt: AI Agent.
- Document-analysis prompts: Document Analysis Workflow.
- Other workflow prompts: Their respective workflows.

AI Provider Integration only executes AI requests.

### Chat Providers

Supported providers:
- `GEMINI`
- `GROQ`

Default provider: `GEMINI`.

The active provider is persisted in application settings.

The MCP tool `change_active_ai_provider` changes the active provider.

Each request must capture an immutable provider/model configuration snapshot at its start. Provider changes affect subsequent requests, not requests already in progress.

Both configured provider integrations may be initialized at application startup. Select the appropriate configured model for each request.

### Embeddings

Use Google GenAI with:

- Model: `gemini-embedding-001`
- Dimensions: `3072`
- Spring AI embedding provider: Google GenAI

All vocabulary, grammar, and document-chunk embeddings use this configuration.

Never silently change the embedding model or dimensions.

A change requires re-embedding affected records and updating corresponding database vector columns and indexes.

---

## 6. Database and Persistence Rules

Use PostgreSQL with pgvector and Flyway for schema migrations and stable reference data.

Follow `docs/DATABASE_DESIGN.md` for the complete schema.

### Essential Data Invariants

Fixed language IDs:
- German: `language_id = 1`
- English: `language_id = 2`

Defaults:
- Active learning language: German.
- Active chat provider: Gemini.

Initialize missing application settings without overwriting existing saved settings.

Relational records are the source of truth. Embeddings support semantic retrieval and must remain consistent with their corresponding knowledge records.

### Uniqueness

Vocabulary:

`(language_id, normalized_word, word_type_id)`

`word_type_id` is mandatory.

Grammar:

`(language_id, normalized_title)`

Enforce important integrity constraints at both application and database levels where appropriate.

### Transactions

Approved document-analysis persistence must be atomic.

The following must be persisted together:

- Document metadata.
- Document analysis.
- Document chunks.
- Vocabulary.
- Grammar.
- Required embeddings.

If any required operation fails, roll back the entire transaction.

Never leave a partially persisted approved analysis.

### Document Deletion

- Deleting a document cascades to its analyses and chunks.
- Vocabulary and grammar records must be preserved.
- Their `analysis_id` references must become `NULL` when the associated analysis is deleted.
- Their embeddings must also be preserved.

Follow the exact foreign-key behavior in `docs/DATABASE_DESIGN.md`.

---

## 7. Document Analysis and Approval Rules

### Analysis Scope

Support:
- Whole-document analysis.
- Selected lesson analysis.
- Selected page-range analysis.

Never silently broaden the requested scope.

If requested page numbers are unavailable, ask the user before falling back to whole-document analysis.

Lesson numbers are numeric values only. Use `NULL` when lesson metadata is unknown.

### Document Persistence

- Store Google Drive metadata, not the original document file.
- Create a document record only after successful user approval and persistence.
- Failed analysis attempts must not create document or analysis records.
- A document may have multiple analyses.
- If the same Drive file and same lesson/page scope have already been analysed, inform the user and ask before creating another analysis.
- Never overwrite or update an existing analysis as part of a new analysis request.

### Approval

Show extracted and structured results before saving.

No document, analysis, chunk, vocabulary, grammar, or embedding records may be persisted before approval.

Direct prompt-created knowledge and modifications or deletions of existing knowledge also require approval before database changes.

Do not introduce a generic approval framework. Implement approval workflows according to the actual operations required.

### Pending Analysis

Distinguish:

- `pendingAnalysisId`: Temporary in-memory identifier for an analysis awaiting approval.
- `analysisId`: Persisted database identifier generated only after successful approval and persistence.

Pending analyses:
- Are stored in Java memory.
- Have no expiration timeout.
- Are not automatically cleaned up by a scheduled job.
- Are lost when the application restarts.
- Are removed after successful approval or rejection.

Protect state transitions against concurrent operations:

`PENDING_APPROVAL → APPROVING → COMPLETED`

After successful persistence, remove the pending item.

If approval fails and the transaction rolls back, restore its state to `PENDING_APPROVAL`.

Do not remove an item while it is being processed.

Rejection removes the pending item without creating database records.

---

## 8. Semantic Retrieval and RAG

Semantic retrieval combines vector similarity with appropriate relational filtering.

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

Required settings:
- Active learning language.
- Active chat provider.

Defaults:
- German (`language_id = 1`).
- Gemini (`GEMINI`).

Initialize missing defaults without overwriting existing user selections.

Model names and provider-specific configuration belong in application configuration, not user-editable database settings.

Each request uses an immutable configuration snapshot.

---

## 10. MCP Interface

Use MCP Streamable HTTP at the default `/mcp` endpoint. Keep local development bound to loopback and validate Host and browser Origin values. Remote deployments require appropriate authentication, authorization, and TLS.

External MCP tools:

- `process_request`
- `get_document_metadata`
- `approve_analysis`
- `reject_analysis`
- `get_settings`
- `change_active_language`
- `change_active_ai_provider`

Follow `docs/MCP_DESIGN.md` for their contracts and argument definitions.

External MCP tools and internal Spring AI `@Tool` methods are separate interfaces.

Both delegate to Application Services. Tool methods must not contain business logic or access repositories directly.

---

## 11. MVP Scope Control

Do not introduce the following unless explicitly approved as future features:

- Multiple AI agents.
- Microservices.
- Conversation-history persistence.
- Persisted exercise history.
- Learning performance tracking.
- Categories or tags.
- OCR or scanned-document processing.
- Generic workflow engines.
- Unnecessary abstraction frameworks.

Exercises are generated on request and are not persisted in the MVP.

Keep implementation aligned with `docs/REQUIREMENTS.md`.

---

## 12. Development Workflow and Collaboration

These rules apply to every implementation task.

### 12.1 Task Assignment and Scope

- Follow `docs/IMPLEMENTATION_PLAN.md` and the approved WBS for the current phase.
- Implement only the task explicitly assigned by the user.
- Do not start subsequent tasks automatically.
- Do not implement future-phase functionality unless it is an explicitly approved dependency.
- Treat WBS approval as approval of the task breakdown, not automatic authorization to implement all tasks.
- Do not silently add, remove, or redefine approved tasks.
- Discuss scope changes with the user before implementing them.

### 12.2 WBS Management

Phase-specific WBS documents belong in `docs/wbs/`.

Use the naming convention:

`PHASE_XX_PHASE_NAME.md`

Rules:

1. Create a phase WBS only when that phase is about to begin.
2. Save the approved WBS as the source of truth for that phase.
3. Preserve the approved task breakdown.
4. Do not update WBS task statuses after each implementation task.
5. Track implementation outcomes during the phase through task completion reports and the current working context.
6. At the end of the phase, update the WBS statuses and relevant implementation notes together in one batch.
7. Mark a task `Completed` only after its acceptance criteria are met and the user has reviewed and accepted the implementation.
8. Use these statuses:
  - `Not Started`
  - `In Progress`
  - `Blocked`
  - `Completed`
9. If the user explicitly requests an earlier WBS update, follow that request.
10. Keep `docs/IMPLEMENTATION_PLAN.md` as the high-level roadmap, not a replacement for phase WBS documents.

Do not modify the WBS merely to record every individual task's progress.

### 12.3 Before Implementation — Planning and Approval

Before modifying files:

1. Inspect the assigned task's acceptance criteria and relevant documentation.
2. Inspect the existing implementation and relevant tests.
3. Identify reusable functionality and affected files.
4. Briefly explain your understanding and proposed implementation.
5. Mention only significant technical decisions, dependencies, risks, and impacts.
6. Ask the user for a decision only when a genuine unresolved choice affects implementation.

Wait for explicit user approval before modifying files.

Keep the planning response concise. Do not reproduce documentation, repeat established architecture decisions, or provide unnecessary implementation details.

Do not modify project files during this stage.

### 12.4 After Approval — Implementation

- Implement only the assigned task and its approved subtasks.
- Follow the approved approach and existing architecture.
- Prefer simple, maintainable solutions.
- Avoid unnecessary abstractions, dependencies, and unrelated refactoring.
- Preserve existing functionality.
- Handle errors appropriately.
- Write appropriate tests.
- Run relevant tests and the appropriate Maven build.
- Verify acceptance criteria.
- Report any implementation deviations and their reasons.

Do not commit or push changes unless explicitly requested.

### 12.5 Completion Report

After each task, provide a concise report containing:

1. Implemented functionality.
2. Files created or modified.
3. Important implementation decisions, only where relevant.
4. Tests and actual results.
5. Maven build result.
6. Acceptance criteria status.
7. Outstanding issues or limitations.
8. What the user should review or understand.
9. The next WBS task, without implementing it.

Avoid repeating the original task description or providing lengthy explanations of routine code changes.

Never claim a task is complete if its acceptance criteria have not been met.

### 12.6 Testing and Quality Assurance

- Prefer focused unit tests for business logic.
- Use integration tests for database interactions, external services, and Spring component integration.
- Test important success and failure scenarios.
- Verify transaction rollback for failed approval.
- Verify repository behavior and database constraints.
- Verify provider selection and configuration snapshots.
- Verify document scope handling.
- Verify pending approval state transitions.
- Verify semantic retrieval filters.
- Verify MCP tool delegation.
- Do not claim tests pass unless they were actually executed.
- Do not weaken or remove tests merely to make the build pass.
- Report tests that could not be executed and explain why.
- Report known failures honestly, including unrelated failures.

## 12.7 Testing and User Code Ownership

- Use the Given-When-Then naming convention for test methods: given[Condition]_when[Action]_then[ExpectedResult].
- Follow practical TDD and BDD principles. Write focused tests that verify expected behavior and acceptance criteria without unnecessary test iterations or explanations.
- Prefer testing observable behavior over implementation details.
- Do not modify, replace, or remove user-written code without prior approval.
- Before proposing changes to user-written code, explain the identified problem, why a change is necessary, and the proposed modification. Wait for explicit approval.
- After approval, make only the agreed, necessary changes. Preserve existing code and functionality. Prefer focused modifications over rewriting entire classes or files.

### 12.8 User Participation and Learning

Act as both an implementation assistant and a technical learning partner.

The user wants to understand important Java, Spring Boot, Spring AI, MCP, database, and AI concepts.

- Explain important technical decisions and relevant concepts.
- Explain why an implementation approach is appropriate.
- For AI functionality, explain relevant Spring AI APIs and underlying concepts.
- Involve the user in important technical decisions.
- Suggest small experiments when they provide meaningful learning value.
- Do not overwhelm the user with routine Java syntax or obvious implementation details.
- Be honest about technical limitations and trade-offs.

For AI-related tasks, identify opportunities for pair programming and hands-on implementation rather than automatically implementing everything.

If the user explicitly wants to implement a task themselves, act as a mentor: explain concepts, break down the work, provide guidance, review their code, and help with testing.

---

## 13. Documentation Maintenance

- Update documentation when implementation requires a genuine correction or clarification.
- Keep documentation consistent with the actual implementation.
- Do not modify architecture or requirements documents merely to describe routine implementation details.
- Do not silently change established decisions.
- Discuss documentation changes that affect requirements or architecture before making them.
- Update the phase WBS only according to the WBS management rules in Section 12.2.

---

## 14. Final Instruction

Prioritize correctness, architectural consistency, maintainability, and the approved MVP scope.

Use the smallest reasonable implementation that satisfies the assigned task.

Avoid unnecessary exploration, repeated documentation reads, verbose explanations, speculative changes, and unrelated work.

Follow the approval-first workflow and never proceed to another task without the user's instruction.

If an unexpected issue blocks implementation, explain it and propose a focused solution instead of silently changing scope.
