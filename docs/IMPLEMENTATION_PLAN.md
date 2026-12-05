# LanguageMate — Implementation Plan

## 1. Purpose

This document defines the implementation roadmap for the LanguageMate MVP.

The plan is organized into phases that build on one another. Each phase should produce working, testable functionality before the next phase begins.

The implementation follows the agreed architecture:

- Java 25
- Spring Boot
- Spring AI 2.0.2
- PostgreSQL with pgvector
- MCP Streamable HTTP over a loopback-only local endpoint
- Gemini and Groq chat providers
- Gemini embeddings using `gemini-embedding-001` (3072 dimensions)
- Google Drive integration
- Modular monolith with one Maven module

The goal is a working portfolio project, not an unnecessarily elaborate framework.

## 2. Implementation Principles

1. Implement one capability at a time.
2. Keep the application runnable throughout development.
3. Test component behavior before integrating complete workflows.
4. Follow the documented component boundaries.
5. Keep business logic outside MCP tool classes.
6. Keep AI prompts in the components or workflows that own them.
7. Use Spring AI's existing `ChatClient` and `@Tool` capabilities instead of building custom frameworks.
8. Use PostgreSQL constraints to enforce important data integrity rules.
9. Persist approved changes atomically.
10. Avoid adding classes, interfaces, packages, dependencies, or abstractions without a concrete need.
11. Update documentation when an agreed architectural or database decision changes.

## 3. Phase Overview

| Phase | Focus                      | Expected result                                |
| ----- | -------------------------- | ---------------------------------------------- |
| 1     | Project foundation         | Runnable Spring Boot application               |
| 2     | Database and persistence   | Database schema and repository implementations |
| 3     | Settings management        | Persistent and runtime application settings    |
| 4     | AI provider integration    | Gemini/Groq chat and Gemini embeddings         |
| 5     | Knowledge management       | Vocabulary and grammar operations              |
| 6     | Semantic retrieval         | Vector-based vocabulary and grammar search     |
| 7     | Google Drive integration   | Authenticated metadata and document retrieval  |
| 8     | Document processing        | Extraction, scope identification, and chunking |
| 9     | Document analysis workflow | Structured vocabulary and grammar analysis     |
| 10    | Approval and persistence   | Pending analysis and atomic approval           |
| 11    | AI Agent                   | Natural-language orchestration                 |
| 12    | MCP interface              | External MCP tools over Streamable HTTP         |
| 13    | RAG and learning workflows | Textbook questions and learning assistance     |
| 14    | Integration and quality    | End-to-end testing and MVP readiness           |

Some phases can be developed in parallel when their dependencies are satisfied, but the recommended implementation order is described below.

---

## 4. Detailed Implementation Phases

### Phase 1 — Project Foundation

**Objective:** Create the application skeleton and establish the development environment.

Tasks:

1. Create the Java 25 Spring Boot project.
2. Configure Maven and dependency management.
3. Add the required Spring AI 2.0.2 dependencies.
4. Add the Spring AI MCP server dependency required by the selected transport.
5. Configure application profiles and local configuration.
6. Create the initial package structure.
7. Configure logging.
8. Add `.gitignore` entries for credentials, local configuration, and generated files.
9. Create the application entry point.
10. Verify that the application starts successfully.

Suggested package structure:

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

The package structure is a starting point. Create subpackages and classes as implementation needs arise rather than generating empty structures in advance.

**Completion criteria:**

- The project builds successfully.
- The application starts with Java 25.
- Configuration is loaded correctly.
- No secrets are committed to Git.

### Phase 2 — Database and Persistence

**Objective:** Establish PostgreSQL persistence and implement the agreed database schema.

Tasks:

1. Configure PostgreSQL and pgvector.
2. Configure Spring Data and the selected persistence technologies.
3. Add Flyway.
4. Create migration scripts for the database tables.
5. Create stable reference data for supported languages and word types.
6. Create database constraints and indexes.
7. Configure vector columns with 3072 dimensions.
8. Implement repository interfaces defined by the owning components.
9. Implement repository adapters in Data Access.
10. Add persistence integration tests.

Tables:

- `language`
- `word_type`
- `vocabulary`
- `vocabulary_embedding`
- `grammar`
- `grammar_embedding`
- `document`
- `document_analysis`
- `document_chunk`
- `settings`

Important database rules:

- German uses `language_id = 1`.
- English uses `language_id = 2`.
- Vocabulary uniqueness is based on `(language_id, normalized_word, word_type_id)`.
- `word_type_id` is mandatory for vocabulary.
- Grammar uniqueness is based on `(language_id, normalized_title)`.
- Document deletion cascades to document analyses and chunks.
- Vocabulary and grammar survive document-analysis deletion.
- Their optional `analysis_id` references use `ON DELETE SET NULL`.
- All embedding vectors use 3072 dimensions.

**Completion criteria:**

- Flyway creates the complete schema.
- Reference data is available.
- Database constraints work as expected.
- Repository integration tests pass.
- Vector columns and required indexes are created successfully.

### Phase 3 — Settings Management

**Objective:** Implement persisted and runtime application settings.

Settings:

- Active learning language.
- Active chat provider.

Defaults:

| Setting                  | Default      |
| ------------------------ | ------------ |
| Active learning language | German (`1`) |
| Active chat provider     | `GEMINI`     |

Tasks:

1. Implement `SettingsRepository`.
2. Implement Settings Management operations.
3. Implement runtime settings management in Application Services.
4. Initialize missing settings on application startup.
5. Preserve existing saved settings.
6. Implement changing the active language.
7. Implement changing the active chat provider.
8. Add validation for supported values.
9. Add unit and integration tests.

Provider and language changes must be persisted before the runtime setting is updated.

Each request must use an immutable snapshot of the relevant runtime configuration.

**Completion criteria:**

- Default settings are initialized correctly.
- Existing settings survive application restarts.
- Language changes are persisted.
- Provider changes are persisted.
- In-flight requests are unaffected by subsequent setting changes.

### Phase 4 — AI Provider Integration

**Objective:** Implement the AI integration boundary.

Tasks:

1. Configure Gemini chat integration.
2. Configure Groq chat integration.
3. Configure the selected model for each provider.
4. Configure Gemini embedding generation.
5. Use `gemini-embedding-001` with 3072 dimensions.
6. Implement a consistent application-facing interface for required AI operations.
7. Resolve the active chat provider using the request configuration snapshot.
8. Implement structured-output support where required.
9. Handle provider errors and unavailable services.
10. Add integration tests.

Embedding configuration:

```properties
spring.ai.model.embedding=google-genai
spring.ai.google.genai.embedding.text.model=gemini-embedding-001
```

Important rules:

- Gemini and Groq are chat providers.
- Gemini is the only embedding provider.
- The active chat provider does not determine the embedding provider.
- AI Provider Integration executes requests but does not own workflow prompts.
- Model names and API credentials are configuration, not database settings.

**Completion criteria:**

- Gemini chat requests work.
- Groq chat requests work.
- Provider selection is respected.
- Embedding generation works with the expected dimension.
- Provider failures are handled consistently.

### Phase 5 — Knowledge Management

**Objective:** Implement structured vocabulary and grammar management.

Tasks:

1. Implement vocabulary creation.
2. Implement vocabulary retrieval.
3. Implement vocabulary updates.
4. Implement vocabulary deletion.
5. Implement grammar creation.
6. Implement grammar retrieval.
7. Implement grammar updates.
8. Implement grammar deletion.
9. Validate required fields.
10. Normalize vocabulary words and grammar titles consistently.
11. Enforce uniqueness through application validation and database constraints.
12. Implement vocabulary and grammar embedding persistence.
13. Add unit and integration tests.

Vocabulary must have a word type.

Translations must contain at least one non-empty value. Examples may be empty.

Vocabulary and grammar embedding records must remain consistent with their corresponding relational records.
Vocabulary and grammar embedding content must follow the field selection and regeneration rules defined in the Database Design document.

Changes that require user approval must not be persisted before approval.

**Completion criteria:**

- Vocabulary CRUD works.
- Grammar CRUD works.
- Validation and uniqueness rules work.
- Embeddings can be stored and retrieved.
- Database integrity is maintained.

### Phase 6 — Semantic Knowledge Retrieval

**Objective:** Implement semantic retrieval for vocabulary and grammar.

Tasks:

1. Implement semantic-search repository interfaces.
2. Implement vector similarity queries.
3. Generate query embeddings using Gemini.
4. Implement vocabulary semantic search.
5. Implement grammar semantic search.
6. Add language filters.
7. Add relevant metadata filters.
8. Return matching records with their relational data.
9. Add tests for similarity ranking and filtering.

Semantic retrieval must respect the active learning language where appropriate.

The relational database remains the source of truth. Embeddings are used for semantic matching.

**Completion criteria:**

- Vocabulary can be retrieved semantically.
- Grammar can be retrieved semantically.
- Language filters work.
- Results include the relevant structured information.
- Vector queries work against the configured 3072-dimensional embeddings.

### Phase 7 — Google Drive Integration

**Objective:** Implement authenticated access to Google Drive.

Tasks:

1. Configure a Google Cloud project and enable the Google Drive API.
2. Configure OAuth2 credentials.
3. Implement local OAuth2 token storage.
4. Store refresh tokens outside the source repository.
5. Implement token refresh and revocation handling.
6. Implement Google Drive file search.
7. Implement metadata retrieval.
8. Implement document download.
9. Implement the `DocumentSource` interface.
10. Add integration tests.

The integration must support retrieving:

- Drive file ID.
- File name.
- MIME type.
- Web view link.
- File size.

The original document remains in Google Drive.

The metadata-only operation must not download or extract the document.

**Completion criteria:**

- OAuth2 authentication works.
- Token refresh works where applicable.
- Google Drive files can be searched.
- Metadata can be retrieved.
- Supported documents can be downloaded.
- Credentials remain outside version control.

### Phase 8 — Document Processing

**Objective:** Convert supported documents into structured, searchable text.

Tasks:

1. Implement PDF text extraction.
2. Implement DOCX text extraction.
3. Implement TXT extraction.
4. Normalize extracted text.
5. Preserve page information where available.
6. Identify requested lesson or page scope.
7. Handle unavailable page information.
8. Divide document content into chunks.
9. Assign page and lesson metadata to chunks.
10. Add processing tests using representative documents.

Scope rules:

- Support page ranges and lesson numbers.
- Store numeric lesson numbers only.
- Use `NULL` when lesson numbers cannot be reliably identified.
- If requested page numbers cannot be established, ask the user before falling back to the entire document.
- Do not silently analyse the whole document when the requested scope is unavailable.

Document Processing does not persist data or generate AI analysis.

**Completion criteria:**

- Supported document formats can be extracted.
- Page metadata is retained where available.
- Scope identification works for supported cases.
- Chunks contain the expected metadata.
- Unsupported documents fail with clear errors.

### Phase 9 — Document Analysis Workflow

**Objective:** Analyse prepared document content and produce structured language-learning data.

Tasks:

1. Define document-analysis prompts.
2. Define structured output models.
3. Implement vocabulary analysis.
4. Implement grammar analysis.
5. Interpret and validate AI-generated output.
6. Generate embeddings for extracted vocabulary and grammar.
7. Coordinate AI Provider Integration.
8. Return a prepared analysis result to Application Services.
9. Add tests for valid, incomplete, and invalid AI responses.

The workflow owns:

- Analysis prompts.
- Structured output definitions.
- Analysis-specific interpretation.
- Analysis-specific validation.

It does not own document extraction, approval, or persistence orchestration.

**Completion criteria:**

- Document content can be analysed.
- Vocabulary and grammar are returned in structured form.
- Embeddings are generated.
- Invalid or incomplete responses are handled.
- Results are returned without creating permanent database records.

### Phase 10 — Approval and Persistence

**Objective:** Implement the pending-analysis lifecycle and atomic approval process.

Tasks:

1. Define the pending-analysis model.
2. Generate unique `pendingAnalysisId` values.
3. Store pending analyses in Java memory.
4. Implement pending-analysis lookup.
5. Implement approval state transitions.
6. Implement rejection state transitions.
7. Implement concurrency protection.
8. Implement the approval transaction.
9. Persist document metadata, analysis, and chunks.
10. Persist vocabulary, grammar, and embeddings.
11. Remove pending data after successful approval or rejection.
12. Restore the pending state after failed approval.
13. Add transaction and concurrency tests.

State transitions:

```text
PENDING_APPROVAL -> APPROVING -> COMPLETED
PENDING_APPROVAL -> REJECTING -> REJECTED
```

After successful completion, the pending item is removed.

After failed approval, the pending item returns to `PENDING_APPROVAL`.

No expiration timestamp, scheduled cleanup, or persistent pending-approval storage is required.

Application restart loses pending analyses. This limitation is accepted for the MVP.

**Completion criteria:**

- Prepared analyses remain in memory until approved or rejected.
- Approval saves all associated data in one transaction.
- Any persistence failure rolls back all changes.
- Failed approval leaves the pending analysis available.
- Rejection creates no database records.
- Concurrent approval/rejection attempts cannot process the same pending item simultaneously.

### Phase 11 — AI Agent

**Objective:** Implement the single internal AI Agent.

Tasks:

1. Configure the Agent's `ChatClient`.
2. Define the Agent system prompt.
3. Implement request handling.
4. Define internal Spring AI `@Tool` methods.
5. Register the required tools with the Agent.
6. Ensure every tool method delegates only to Application Services.
7. Implement request-scoped context.
8. Implement clarification handling.
9. Implement outcome handling.
10. Add tests for tool selection and workflow execution.

Expected outcomes:

- `COMPLETED`
- `AWAITING_APPROVAL`
- `NEEDS_CLARIFICATION`
- `FAILED`

The Agent must not:

- Access repositories directly.
- Call business-management components directly.
- Persist conversation history.
- Implement database transactions.
- Own document-analysis prompts.

Spring AI handles the tool-calling cycle. Do not introduce a custom agent framework or custom tool registry.

**Completion criteria:**

- Natural-language requests reach the Agent.
- The Agent selects appropriate internal tools.
- Tools invoke Application Services.
- Multi-step tool calling works.
- Clarification and approval outcomes are handled correctly.

### Phase 12 — MCP Interface

**Objective:** Expose LanguageMate capabilities through MCP Streamable HTTP over a loopback-only endpoint.

Tasks:

1. Configure the Streamable HTTP MCP server and local access boundary.
2. Implement `process_request`.
3. Implement `get_document_metadata`.
4. Implement `approve_analysis`.
5. Implement `reject_analysis`.
6. Implement `get_settings`.
7. Implement `change_active_language`.
8. Implement `change_active_ai_provider`.
9. Define and validate tool input schemas.
10. Define predictable tool responses.
11. Configure a local MCP client to connect to LanguageMate's `/mcp` endpoint.
12. Test the complete MCP interaction.

Important distinction:

- MCP tools are exposed to ChatGPT Desktop.
- Spring AI `@Tool` methods are internal tools used by the AI Agent.

The two tool sets must remain separate.

**Completion criteria:**

- ChatGPT Desktop connects successfully.
- All seven MCP tools are available.
- Direct tools invoke Application Services.
- `process_request` invokes the AI Agent.
- Approval and rejection work through MCP.
- Tool errors are understandable and actionable.

### Phase 13 — RAG and Learning Workflows

**Objective:** Implement the language-learning workflows that use stored knowledge and document content.

Tasks:

1. Implement semantic document-chunk retrieval.
2. Implement textbook-content retrieval.
3. Implement textbook question answering.
4. Implement general language question answering.
5. Implement combined textbook and general-knowledge answers.
6. Implement paragraph generation using saved vocabulary.
7. Implement exercise generation.
8. Implement grammar explanations with examples.
9. Apply active-language context.
10. Add workflow tests.

RAG workflows should:

- Retrieve relevant information before generating grounded answers.
- Apply language and document-scope filters where appropriate.
- Use document content as the source for textbook-specific answers.
- Distinguish textbook-derived information from general knowledge when both are used.
- Avoid inventing textbook content when retrieval does not provide supporting evidence.

Exercises are generated on request. Exercise history and performance tracking are not persisted in the MVP.

**Completion criteria:**

- Textbook content can be retrieved semantically.
- Textbook questions can be answered using retrieved context.
- General language questions work.
- Combined answers distinguish their information sources.
- Paragraph and exercise generation work.
- Active language is respected.

### Phase 14 — Integration and Quality

**Objective:** Verify that the complete application works reliably.

Tasks:

1. Run all unit tests.
2. Run database integration tests.
3. Run AI integration tests.
4. Run Google Drive integration tests.
5. Test MCP connectivity.
6. Test complete document-analysis and approval workflows.
7. Test provider switching.
8. Test semantic retrieval.
9. Test failure and rollback scenarios.
10. Review logging and error handling.
11. Review credentials and secret management.
12. Update README and setup instructions.

Important end-to-end scenarios:

- Start the application with no existing settings.
- Verify default German and Gemini settings.
- Change the active learning language.
- Change the active chat provider.
- Retrieve Google Drive metadata.
- Analyse a selected document scope.
- Review the proposed vocabulary and grammar.
- Reject an analysis and verify no records were saved.
- Approve an analysis and verify all records were saved.
- Simulate a persistence failure and verify complete rollback.
- Search saved vocabulary and grammar semantically.
- Retrieve textbook content and answer a textbook question.
- Restart the application and verify persisted data and settings remain available.
- Verify that pending analyses are lost after restart, as expected.

**Completion criteria:**

- All critical workflows pass.
- No partial approval data is persisted.
- Provider selection behaves correctly.
- Semantic retrieval returns relevant results.
- MCP interaction works from ChatGPT Desktop.
- Setup and execution instructions are documented.

---

## 5. Testing Strategy

Testing should be applied throughout development rather than postponed until the end.

### 5.1 Unit tests

Focus on:

- Application Services orchestration.
- Knowledge Management validation.
- Document Processing scope and chunking logic.
- Document Analysis Workflow result interpretation.
- Pending-analysis state transitions.
- Runtime settings behavior.
- AI Agent tool selection and result handling.

Mock external dependencies when testing business behavior.

### 5.2 Integration tests

Focus on:

- Repository implementations.
- PostgreSQL constraints.
- Vector similarity queries.
- Transaction rollback.
- Flyway migrations.
- Spring AI configuration.
- MCP tool registration.

Use a real PostgreSQL/pgvector test environment for database and vector integration tests where practical.

### 5.3 External service tests

Test Gemini, Groq, and Google Drive separately from core business logic.

External API tests should be distinguishable from ordinary automated tests because they require credentials, network access, and may incur usage costs.

### 5.4 End-to-end tests

Prioritize the complete user journeys:

1. Change settings.
2. Retrieve document metadata.
3. Analyse a document.
4. Approve or reject the analysis.
5. Retrieve saved knowledge.
6. Ask textbook questions.
7. Generate language-learning material.

---

## 6. MVP Completion Criteria

The MVP is complete when the following capabilities work:

- A local MCP client connects to LanguageMate through Streamable HTTP at `/mcp`.
- The user can change the active learning language.
- The user can change the active chat provider.
- Gemini and Groq chat integration work.
- Gemini embeddings work with the selected model and dimensions.
- Google Drive metadata and content retrieval work.
- PDF, DOCX, and TXT content can be processed.
- Document analyses produce structured vocabulary and grammar.
- Proposed changes are shown before persistence.
- Approval and rejection work correctly.
- Approved analysis data is saved atomically.
- Vocabulary and grammar CRUD operations work.
- Semantic retrieval works for vocabulary, grammar, and document chunks.
- Textbook RAG workflows work.
- General language-learning workflows work.
- No conversation history or exercise history is persisted.
- Documentation and local setup instructions are complete.

## 7. Implementation Scope Control

The following items are explicitly outside the MVP:

- Multiple AI agents.
- Microservices.
- Distributed deployment.
- Kubernetes.
- Persistent conversation history.
- Persistent pending approval storage.
- Pending-analysis expiration and scheduled cleanup.
- OCR and scanned-document processing.
- Categories and tags.
- Exercise history and performance tracking.
- Multi-user authentication and authorization.
- Additional embedding providers.
- A custom tool-calling framework.
- A separate workflow engine.

New requirements should be evaluated against the MVP goals before implementation.

The preferred approach is to complete the smallest useful implementation, verify it, and extend it only when a concrete need appears.
