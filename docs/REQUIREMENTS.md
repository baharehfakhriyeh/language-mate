# LanguageMate — Requirements

## 1. Purpose

LanguageMate is a local-first, AI-powered language-learning assistant. It enables users to analyse learning materials, manage vocabulary and grammar, retrieve relevant knowledge, and practise a language through AI-assisted workflows.

The application uses ChatGPT Desktop as its initial conversational interface through the Model Context Protocol (MCP).

This document defines the functional requirements, non-functional requirements, supported workflows, and MVP scope.

## 2. Product Scope

### 2.1 Goals

The application must:

- Analyse language-learning documents and extract vocabulary and grammar.
- Maintain a persistent knowledge base of vocabulary and grammar.
- Retrieve relevant learning knowledge through structured and semantic search.
- Retrieve textbook content and use it to answer questions.
- Generate language-learning content based on saved knowledge and document context.
- Support multiple learning languages.
- Support multiple AI providers for chat and generation.
- Use a consistent embedding provider across all knowledge types.
- Allow users to review and approve document-analysis results before persistence.

### 2.2 Target Usage

The MVP is designed for one user running LanguageMate locally.

The application exposes an MCP Streamable HTTP endpoint bound to loopback for local MCP clients.

Multi-user access, remote hosting, and a separate web interface are outside the MVP scope.

## 3. Functional Requirements

### FR-01: Application Settings

The application must:

- Persist the active learning language.
- Persist the active chat AI provider.
- Use German as the default learning language.
- Support German and English initially.
- Support Gemini and Groq as chat AI providers.
- Use Gemini as the embedding provider regardless of the selected chat provider.
- Load persisted settings during application startup.
- Apply provider and language changes to subsequent requests without disrupting requests already in progress.

### FR-02: Google Drive Integration

The application must:

- Authenticate with Google Drive using OAuth2.
- Use read-only access to Drive files where possible.
- Retrieve document metadata, including file ID, name, MIME type, file size, and web link.
- Retrieve document content when required for document analysis or content retrieval.
- Support PDF, DOCX, and TXT documents.
- Keep original documents in Google Drive.

Metadata retrieval must not download document content or create database records.

### FR-03: Document Processing

The application must:

- Retrieve document content through the configured document source.
- Extract text from supported document formats.
- Identify the requested document scope, such as the entire document or selected lessons.
- Normalize and prepare extracted content for further processing.
- Divide prepared content into chunks.
- Associate chunks with available metadata, including page numbers and lesson numbers.

Scanned PDFs requiring OCR are not supported in the MVP.

Document Processing must not perform AI-based vocabulary or grammar analysis and must not persist application data.

### FR-04: Document Analysis

The application must:

- Analyse an entire document or a selected scope.
- Extract vocabulary and grammar using AI.
- Produce structured analysis results.
- Generate embeddings for the extracted knowledge and document chunks.
- Preserve document and lesson associations.
- Validate the analysis result before presenting it for approval.
- Return a pending analysis identifier and summary to the user.

Document analysis results must not be permanently persisted before user approval.

### FR-05: Analysis Approval and Rejection

The application must:

- Allow users to approve or reject a pending analysis.
- Persist approved analysis results.
- Discard rejected analysis results without creating permanent records.
- Save document metadata, analysis records, document chunks, vocabulary, grammar, and their embeddings as one transactional operation.
- Roll back all database changes if approval persistence fails.
- Keep the pending analysis available for another attempt after a failed approval.
- Prevent simultaneous approval and rejection operations for the same pending analysis.
- Remove successfully approved or rejected pending analyses from memory.

Pending analyses are stored in application memory in the MVP. They are lost when the application restarts.

### FR-06: Vocabulary Management

The application must support:

- Adding vocabulary.
- Updating vocabulary.
- Deleting vocabulary.
- Retrieving vocabulary by filters.
- Searching vocabulary semantically.
- Storing translations and examples.
- Associating vocabulary with its source document analysis when applicable.
- Associating vocabulary with a learning language and word type.
- Storing vocabulary embeddings.

A vocabulary record must have at least one non-empty translation.

The application must preserve the original word and maintain a normalized representation for duplicate detection.

### FR-07: Grammar Management

The application must support:

- Adding grammar records.
- Updating grammar records.
- Deleting grammar records.
- Retrieving grammar records.
- Searching grammar semantically.
- Associating grammar with its learning language.
- Associating grammar with its source document analysis when applicable.
- Storing grammar embeddings.

### FR-08: Semantic Knowledge Retrieval

The application must provide semantic search for:

- Vocabulary.
- Grammar.
- Document chunks.

Semantic retrieval must:

- Generate query embeddings using Gemini.
- Use the same embedding model for queries and stored embeddings.
- Use pgvector for similarity search.
- Support metadata filtering alongside vector similarity.
- Return relevant results with available source metadata.

Supported filters include learning language, word type, document, and lesson numbers where applicable.

Lesson filtering requirements:

- Document chunks must be filtered using their own lesson metadata.
- Vocabulary and grammar lesson filtering must use their associated document analysis.
- Lesson numbers must be represented as numeric values.
- Chunks without identifiable lesson metadata must not be assumed to belong to a requested lesson.

### FR-09: Document Content Retrieval

The application must retrieve relevant document chunks from stored document content.

Retrieval must support semantic similarity and applicable metadata filters, including document and lesson numbers.

### FR-10: Retrieval-Augmented Generation

The application must support answering questions using retrieved learning materials.

The AI Agent must be able to:

- Understand the user's question.
- Request relevant document chunks or saved knowledge.
- Evaluate the retrieved context.
- Request additional retrieval when necessary.
- Generate an answer grounded in retrieved material.
- Distinguish available source context from general model knowledge where appropriate.
- Include source references when available.

### FR-11: AI-Assisted Learning

The application must support the following learning workflows:

- Answering general language questions.
- Explaining grammar with examples.
- Generating paragraphs using saved vocabulary.
- Generating language exercises.
- Answering questions using textbook content.
- Combining textbook content with general language knowledge.
- Retrieving vocabulary and grammar relevant to a user's question.

These workflows are coordinated by the AI Agent using application tools and relevant knowledge-retrieval capabilities.

### FR-12: MCP Interface

The application must expose its capabilities through MCP Streamable HTTP at the default `/mcp` endpoint.

For local operation, the HTTP server must bind to loopback and reject non-loopback Host values and non-local browser Origin values. Remote deployment requires an appropriate authentication, authorization, and TLS boundary.

The MCP interface must support direct application operations and agent-driven requests.

The initial MCP tools are:

**Direct operations**

- `get_document_metadata`
- `approve_analysis`
- `reject_analysis`
- `get_settings`
- `change_active_language`
- `change_active_ai_provider`

**Agent-driven operation**

- `process_request`

The MCP interface must remain separate from the core business logic so that other client interfaces can be added in the future.

## 4. Supported Workflows

The following workflows define the intended MVP capabilities.

| #   | Workflow                                        | Interaction  |
| --- | ----------------------------------------------- | ------------ |
| 1   | Retrieve Google Drive document metadata         | Direct       |
| 2   | Analyse a document or selected lessons          | Agent-driven |
| 3   | Approve document analysis                       | Direct       |
| 4   | Reject document analysis                        | Direct       |
| 5   | Clarify document-analysis scope                 | Agent-driven |
| 6   | Add vocabulary                                  | Agent-driven |
| 7   | Update vocabulary                               | Agent-driven |
| 8   | Delete vocabulary                               | Agent-driven |
| 9   | Manage grammar records (CRUD)                   | Agent-driven |
| 10  | Retrieve vocabulary using filters               | Agent-driven |
| 11  | Perform semantic vocabulary search              | Agent-driven |
| 12  | Perform semantic grammar search                 | Agent-driven |
| 13  | Retrieve textbook content                       | Agent-driven |
| 14  | Answer textbook questions using RAG             | Agent-driven |
| 15  | Answer general language questions               | Agent-driven |
| 16  | Combine textbook content with general knowledge | Agent-driven |
| 17  | Generate a paragraph using saved vocabulary     | Agent-driven |
| 18  | Generate exercises                              | Agent-driven |
| 19  | Generate grammar explanations with examples     | Agent-driven |
| 20  | Change the active learning language             | Direct       |
| 21  | Change the active AI provider                   | Direct       |
| 22  | Retrieve application settings                   | Direct       |

**Direct:** The MCP interface invokes Application Services without involving the AI Agent.

**Agent-driven:** The MCP interface sends the request to the AI Agent, which determines the appropriate operations and invokes registered tools.

## 5. Non-Functional Requirements

### NFR-01: Architecture

- The application must follow a modular monolith architecture.
- It must run as one Spring Boot application.
- Business components must have clear responsibilities and dependency boundaries.
- Core business logic must not depend on MCP-specific implementation details.
- The MVP must not introduce microservices or multiple AI agents.

### NFR-02: Technology

The application must use:

- Java 25.
- Spring Boot.
- Spring AI 2.0.2.
- PostgreSQL.
- pgvector.
- Maven.
- MCP Streamable HTTP over a loopback-only local endpoint.

### NFR-03: Data Persistence

- Learning knowledge and application settings must persist across application restarts.
- Document metadata, analysis records, and chunks must persist after approval.
- Embeddings must be stored alongside their associated knowledge or document data.
- Database writes during analysis approval must be transactional.
- Flyway must manage database schema migrations.

Conversation history is not persisted in the MVP.

### NFR-04: AI Provider Independence

- The application must support Gemini and Groq for chat and generation.
- Provider-specific implementation details must be isolated in AI Provider Integration.
- Embeddings must always use Gemini.
- Changing the active chat provider must not change the embedding provider.
- Provider configuration must be externalized from business logic.

### NFR-05: Data Integrity

- Database constraints must enforce applicable uniqueness and relationship rules.
- Approved analysis data must be persisted consistently.
- Failed approval must not leave partially persisted data.
- Pending-analysis state transitions must prevent conflicting operations.
- Source associations must be preserved where applicable.

### NFR-06: Security

- API credentials must not be committed to version control.
- Google Drive access must use OAuth2.
- Google Drive permissions should follow the principle of least privilege.
- Application operations must validate input before modifying persistent data.
- External AI-provider errors must be handled without exposing credentials or sensitive configuration.

### NFR-07: Maintainability

- Code must be organized by business responsibility.
- Repository interfaces must belong to the components that own the corresponding business data.
- Data Access must provide persistence implementations rather than own business rules.
- AI prompts must be maintained by the agent or workflow that uses them.
- Database schema changes must be versioned through Flyway.

### NFR-08: Local-First Operation

- The application must be runnable locally.
- PostgreSQL and pgvector must be the primary persistence infrastructure.
- The application must communicate with MCP clients through its local Streamable HTTP endpoint.
- Original learning documents must remain in Google Drive.

## 6. MVP Constraints and Out of Scope

The following capabilities are explicitly excluded from the MVP:

- Multi-user authentication and authorization.
- Multiple AI agents.
- Microservices and distributed deployment.
- A dedicated web or mobile user interface.
- Conversation-history persistence.
- Persistent storage of pending analyses before approval.
- OCR and scanned-document processing.
- A separate vector database.
- A separate Google Drive MCP server.
- MCP resources and MCP prompts.
- Distributed locks or a workflow engine.
- Automatic synchronization of changes made to original Google Drive documents.

These capabilities may be considered in future versions if needed.

## 7. MVP Acceptance Criteria

The MVP is considered functionally complete when the following conditions are met:

1. The application starts locally with Java 25 and connects to PostgreSQL with pgvector.
2. Application settings are loaded from persistent storage.
3. The user can retrieve Google Drive document metadata without downloading or persisting the document.
4. The user can request analysis of an entire supported document or selected lessons.
5. The application can extract and prepare document content and generate structured vocabulary and grammar results.
6. Analysis results remain pending until the user explicitly approves them.
7. Approval persists all related analysis data and embeddings transactionally.
8. Rejection discards the pending analysis without persisting its results.
9. Vocabulary and grammar can be managed and retrieved.
10. Semantic search works for vocabulary, grammar, and document chunks.
11. Search supports applicable metadata filters, including lesson numbers.
12. The AI Agent can answer questions using retrieved textbook content.
13. The AI Agent supports the defined language-learning workflows.
14. The user can change the active learning language and chat AI provider.
15. ChatGPT Desktop can access the application through the defined MCP tools.
16. The application handles failed operations without corrupting persistent data.

## 8. Requirement Evolution

This document defines the MVP baseline.

Any future change to the product scope or requirements should be reflected here and checked against the architecture, database design, AI/RAG design, and MCP design documents to maintain consistency.
