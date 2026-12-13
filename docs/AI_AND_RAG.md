# LanguageMate — AI and RAG Design

## 1. Purpose

This document describes how LanguageMate uses AI models, Spring AI, semantic embeddings, and Retrieval-Augmented Generation (RAG).

It defines:

- Internal AI Agent responsibilities.
- Spring AI integration and tool calling.
- Chat provider selection.
- Embedding generation.
- Semantic Knowledge Retrieval.
- RAG workflows.
- AI prompts and structured outputs.
- Error handling and data consistency.

The design follows the finalized modular-monolith architecture and uses Java 25, Spring Boot, and Spring AI 2.0.2.

## 2. AI technology baseline

| Area | Technology |
|---|---|
| Java | Java 25 |
| Spring AI | 2.0.2 |
| Agent implementation | Spring AI `ChatClient` |
| Tool calling | Spring AI `@Tool` |
| Chat providers | Gemini and Groq |
| Embedding provider | Google GenAI |
| Embedding model | `gemini-embedding-001` |
| Embedding dimensions | 3072 |
| Vector storage | PostgreSQL with pgvector |
| Retrieval approach | Semantic search with relational filtering |
| Conversation history | Not persisted in the MVP |

There is one internal AI Agent in LanguageMate. Multiple agents, agent-to-agent communication, and custom agent orchestration frameworks are out of scope.

## 3. AI architecture

### 3.1 Internal AI Agent

The AI Agent is responsible for understanding user requests and coordinating intelligent workflows.

Its responsibilities include:

- Understanding user intent.
- Determining which application operations are needed.
- Selecting and invoking available tools.
- Interpreting tool results.
- Deciding whether additional tool calls are necessary.
- Generating responses using retrieved knowledge and model reasoning.
- Asking for clarification when the request is ambiguous.
- Communicating approval requirements and workflow outcomes.

The AI Agent uses Spring AI `ChatClient` and the configured active chat provider.

It does not directly access repositories or business-management components.

The mandatory dependency direction is:

```text
AI Agent
    |
    v
Application Services
    |
    v
Business Components
    |
    v
Data Access
```

The AI Agent interacts with application operations through Spring AI `@Tool` methods. These methods delegate to Application Services.

### 3.2 AI Provider Integration

AI Provider Integration encapsulates communication with external AI providers.

It supports:

- Gemini chat models.
- Groq chat models.
- Gemini embedding generation.
- Structured output generation where supported.
- Provider-specific configuration and error handling.

The component provides the appropriate chat model or client based on the active provider configuration supplied for a request.

It does not own application workflow prompts. Prompts belong to the AI Agent or the relevant workflow.

### 3.3 Prompt ownership

Prompts are defined by the component or workflow that owns the corresponding behavior.

| Prompt | Owner |
|---|---|
| Agent system prompt | AI Agent |
| Document analysis prompts | Document Analysis Workflow |
| Vocabulary and grammar analysis instructions | Document Analysis Workflow |
| Other workflow-specific prompts | Relevant workflow |

AI Provider Integration executes model requests but does not own or define application workflow prompts.

## 4. Chat provider selection

### 4.1 Supported providers

LanguageMate supports two chat providers:

- Gemini
- Groq

The active provider is stored in the database through Settings Management.

The default provider is Gemini.

### 4.2 Changing the active provider

The user changes the active provider through the MCP tool:

`change_active_ai_provider`

The operation follows this flow:

1. MCP Interface receives the request.
2. Application Services validates the requested provider.
3. Settings Management persists the selection.
4. After successful persistence, Application Services updates Runtime Settings.
5. Subsequent requests use the newly selected provider.

The provider selection must not require an application restart.

### 4.3 Default provider initialization

If no active provider has been saved, Gemini is used as the default.

At application startup:

- Load the persisted provider setting.
- If it exists, use the saved provider.
- If it does not exist, initialize it to Gemini.
- Do not overwrite an existing user selection.

### 4.4 Runtime provider selection

The AI Agent uses the currently active provider for each new request.

Both provider configurations can be initialized at application startup. AI Provider Integration selects the appropriate configured chat model or client using the request's provider configuration.

Each request captures an immutable Runtime Settings snapshot at its beginning.

The snapshot includes the active provider and relevant model configuration. The same snapshot is used throughout that request, even if the user changes the provider while the request is running.

Conceptual flow:

```text
User Request
     |
     v
Application Runtime Settings
     |
     v
Capture Request Configuration
     |
     v
AI Agent
     |
     v
AI Provider Integration
     |
     +------ Gemini Chat Model
     |
     +------ Groq Chat Model
```

The AI Agent must not contain provider-specific selection logic.

### 4.5 Embeddings are independent of chat provider selection

Changing the active chat provider does not change the embedding provider.

Gemini remains the embedding provider regardless of whether Gemini or Groq is selected for chat.

## 5. Embedding generation

### 5.1 Configuration

LanguageMate uses the following Spring AI configuration:

```properties
spring.ai.model.embedding=google-genai
spring.ai.google.genai.embedding.text.model=gemini-embedding-001
```

The configured embedding model is `gemini-embedding-001`.

The selected output dimension is 3072.

### 5.2 Embedding use cases

Embeddings are generated for three types of knowledge:

1. Vocabulary.
2. Grammar.
3. Document chunks.

All three use the same embedding model and vector dimension.

| Knowledge type | Storage |
|---|---|
| Vocabulary | `vocabulary_embedding` |
| Grammar | `grammar_embedding` |
| Document chunks | `document_chunk.embedding` |

All corresponding vector columns use PostgreSQL `VECTOR(3072)`.

### 5.3 Embedding lifecycle

Embedding generation is part of the corresponding knowledge-management or document-analysis workflow.

For vocabulary:

- Generate an embedding when a new vocabulary record is created.
- Regenerate it when embedding-relevant content changes.
- Do not regenerate it for unrelated changes.
- Delete its embedding when the vocabulary record is deleted.

For grammar:

- Generate an embedding when a new grammar record is created.
- Regenerate it when embedding-relevant content changes.
- Do not regenerate it for unrelated changes.
- Delete its embedding when the grammar record is deleted.

For document chunks:

- Generate embeddings during document analysis.
- Prepare the embeddings before requesting approval.
- Persist chunks and embeddings together after approval.

### 5.4 Embedding failures

Embedding generation is required for records that participate in semantic retrieval.

If embedding generation fails:

- Do not treat the corresponding knowledge item as successfully prepared.
- Do not persist a partially completed approved analysis.
- Return an appropriate error to the application workflow.
- Preserve transaction atomicity.

For vocabulary or grammar create/update operations, failure to generate the required embedding must prevent the corresponding database operation from committing.

### 5.5 Model and dimension consistency

All vectors used in the same semantic search space must be generated using compatible embedding configurations.

The MVP uses:

- Provider: Google GenAI.
- Model: `gemini-embedding-001`.
- Dimension: 3072.

Changing the model or dimension later requires regenerating the affected embeddings and updating the database vector column definitions and indexes.

Existing vectors must not be truncated to simulate a different embedding dimension.

## 6. Semantic Knowledge Retrieval

### 6.1 Purpose

Semantic Knowledge Retrieval provides similarity-based search across saved learning knowledge.

It supports:

- Vocabulary retrieval.
- Grammar retrieval.
- Document chunk retrieval.

The component owns semantic search operations and their repository interfaces.

### 6.2 Retrieval mechanism

The retrieval process is:

1. Receive a natural-language query and retrieval filters.
2. Generate a query embedding using Gemini.
3. Execute vector similarity search in PostgreSQL using pgvector.
4. Apply applicable relational filters.
5. Return the most relevant matching records.

The query embedding must use the same embedding configuration as the stored vectors.

### 6.3 Vocabulary semantic search

Vocabulary semantic search uses `vocabulary_embedding`.

The retrieval can apply relational filters such as:

- Learning language.
- Word type.
- Source analysis.
- Lesson number.

Lesson filtering uses the relationship between vocabulary and `document_analysis` through `analysis_id`.

### 6.4 Grammar semantic search

Grammar semantic search uses `grammar_embedding`.

Applicable filters include:

- Learning language.
- Source analysis.
- Lesson number.

Lesson filtering uses the relationship between grammar and `document_analysis` through `analysis_id`.

### 6.5 Document chunk semantic search

Document chunk search uses the embedding stored directly in `document_chunk`.

Applicable filters include:

- Document.
- Analysis.
- Page number.
- Lesson numbers.

Lesson filtering uses `document_chunk.lesson_numbers`.

Chunks with unknown lesson associations (`NULL`) must not be treated as belonging to a requested lesson.

### 6.6 Relational data remains the source of truth

Embeddings support semantic matching. They do not replace relational records.

Vocabulary, grammar, document metadata, and analysis records are retrieved and managed through their relational data.

Semantic Knowledge Retrieval uses vector similarity together with relational filtering.

The application must not rely on embeddings alone for exact operations such as:

- Retrieving a specific vocabulary record.
- Checking whether a vocabulary item already exists.
- Deleting a vocabulary record.
- Retrieving all vocabulary from a particular analysis.
- Applying exact language or lesson filters.

## 7. Retrieval-Augmented Generation

### 7.1 Purpose

RAG allows LanguageMate to answer questions using saved textbook content and learning knowledge rather than relying exclusively on the model's general knowledge.

RAG is an AI Agent workflow, not a separate top-level architecture component.

The AI Agent coordinates the workflow and uses Application Services to access the required operations.

### 7.2 Document-based RAG workflow

Example request:

"Explain the difference between these two grammar structures using my textbook."

The workflow is:

1. AI Agent understands the request.
2. AI Agent determines that textbook knowledge is needed.
3. AI Agent invokes the appropriate application operation through a Spring AI tool.
4. Application Services coordinates Semantic Knowledge Retrieval.
5. Semantic Knowledge Retrieval generates the query embedding.
6. Relevant document chunks are retrieved using vector similarity and applicable metadata filters.
7. Retrieved content is returned to the AI Agent.
8. The AI Agent uses the retrieved content as context for model generation.
9. The selected chat model generates the answer.
10. The AI Agent returns the response.

The answer should be grounded in the retrieved textbook content. The Agent should distinguish textbook information from general knowledge when both are used.

### 7.3 Vocabulary-based generation

Example request:

"Write a short paragraph using 10 words from my last German lesson."

The workflow is:

1. AI Agent understands the request.
2. AI Agent invokes the relevant application operation.
3. Application Services retrieves vocabulary using relational filters.
4. The selected vocabulary is supplied to the AI Agent as context.
5. The selected chat model generates the paragraph.
6. The AI Agent returns the result.

Exact vocabulary selection should use relational queries when the user specifies a lesson, analysis, or number of words. Semantic retrieval is used when the request is based on meaning rather than exact identifiers or filters.

### 7.4 Combining textbook content and general knowledge

Some requests require both retrieved textbook content and general language knowledge.

Example:

"Explain this grammar rule from my textbook and give me some additional examples."

The AI Agent retrieves the relevant textbook content and uses the selected chat model to generate an explanation and additional examples.

The response should make clear which information comes from the textbook and which examples or explanations are generated as additional assistance.

## 8. Document analysis and structured output

Document analysis is a specialized workflow service within the application layer.

It owns:

- Document-analysis prompts.
- Structured output definitions.
- Analysis-result interpretation.
- Analysis-specific validation.

The workflow uses AI Provider Integration to call the selected chat model.

It produces structured vocabulary and grammar results, along with the information needed by the application to prepare and validate the analysis.

### 8.1 Analysis process

1. For Google Drive analysis, Document Processing retrieves and extracts the requested scoped content. For user-provided text, Application Services supplies the text directly and prepares chunks when appropriate; it does not use Google Drive or create a `Document`.
2. Application Services invokes Document Analysis Workflow for either source.
3. The workflow prepares the model request using its own prompts.
4. AI Provider Integration invokes the selected chat model.
5. The model returns structured analysis output.
6. The workflow interprets and validates the output.
7. Embeddings are generated using Gemini.
8. The prepared result is returned to Application Services.
9. Application Services registers the result as pending approval.

The workflow does not directly persist the analysis.

### 8.2 Approval and persistence

Prepared analysis results are not persisted before user approval.

The pending result is held temporarily in application memory.

After approval, Application Services coordinates the required business components and saves source-specific data within one transaction. Google Drive approval saves/reuses document metadata plus the analysis, chunks, vocabulary, grammar, and embeddings. User-provided text approval saves the analysis without a document association, its chunks, vocabulary, grammar, and embeddings.

A failure must roll back the complete database operation.

### 8.3 User-provided text preparation contract

The internal Spring AI tool `prepare_knowledge` accepts arbitrary user-provided text, including pasted paragraphs and manually supplied word lists. It uses the request's active-language snapshot and the existing Document Analysis Workflow to prepare vocabulary and grammar candidates. Longer text is chunked when appropriate; a word list may produce vocabulary candidates without grammar candidates.

Vocabulary candidates are resolved against available word types. When a word has multiple applicable available types, each interpretation is prepared as a separate candidate. Duplicate detection uses the existing `(language_id, normalized_word, word_type_id)` key, so one existing type does not suppress another type candidate. The result separates vocabulary, grammar, and duplicates for review.

The workflow returns a pending result through the existing in-memory pending-analysis model and lifecycle. No `Document`, `DocumentAnalysis`, `DocumentChunk`, vocabulary, grammar, or embedding records are persisted before approval. Approval persists the analysis with no document association, its chunks, and accepted knowledge atomically. Rejection discards the pending data. No separate pending-preparation model or generic workflow abstraction is introduced.

### 8.4 Vocabulary retrieval and date contract

The `find_vocabulary` internal tool accepts optional word-type names, ISO calendar dates (`YYYY-MM-DD`) for a date or inclusive range, an optional IANA timezone, and a recent-result count. The agent interprets user date expressions and passes normalized dates to the tool; numeric dates use day/month/year order. A month without a year requires clarification unless the year is established by the request context. Month/year requests are represented by the first and last calendar dates of that month. The application validates the timezone, defaults to UTC when absent, and converts inclusive calendar dates to start-inclusive/end-exclusive `Instant` bounds before querying PostgreSQL. All retrieval uses the active language captured at request start. Word-type names are resolved in application/business services and returned in readable form; the agent does not guess database IDs.

Recent-first retrieval orders by `createdAt` descending with a deterministic secondary key, and applies its limit after ordering. When requested, the agent may generate German Präteritum and Perfekt forms, including the Perfekt auxiliary, for retrieved saved verbs. These forms are generated response content, not persisted vocabulary fields; retrieved records remain authoritative for which words are saved.

## 9. AI Agent execution and tool calling

### 9.1 Spring AI tool calling

LanguageMate uses Spring AI 2.0.2 `@Tool` methods for application operations exposed to the AI Agent.

The AI Agent can decide when to invoke an available tool based on the user's request and the tool descriptions.

Spring AI handles the tool-calling mechanism, including tool descriptions, schema exposure, and the model interaction cycle.

No custom tool registry, custom tool schema engine, or separate tool execution framework is required for the MVP.

### 9.2 Tool execution direction

The execution path is:

```text
ChatGPT Desktop
       |
       v
MCP Interface
       |
       v
AI Agent
       |
       v
Spring AI ChatClient
       |
       v
Spring AI @Tool Method
       |
       v
Application Services
       |
       v
Business Components
       |
       v
Data Access
```

The `@Tool` methods must delegate only to Application Services.

The AI Agent must never access repositories or business-management components directly.

### 9.3 Iterative execution

A request may require multiple tool calls.

Conceptual execution:

1. The AI Agent receives the request.
2. The selected chat model evaluates the request.
3. The model requests a tool call when an application operation is required.
4. Spring AI invokes the registered `@Tool` method.
5. Application Services executes the operation.
6. The tool result is returned to the model.
7. The model may request another tool call.
8. The AI Agent produces the final response when the operation is complete.

The application remains responsible for validating inputs, enforcing business rules, managing approval, and maintaining data consistency.

## 10. Request context and conversation history

The MVP does not persist conversation history or request-response history.

Each request uses transient execution context.

The context may contain:

- Current request information.
- Active learning language.
- Active chat provider and model configuration snapshot.
- Current workflow state.
- Tool results.
- Pending analysis identifiers where applicable.

The context exists only for the current request or workflow execution.

No conversation-history database table or persistent memory subsystem is included in the MVP.

## 11. Agent outcomes and error handling

The AI Agent uses the following application-level outcome statuses:

| Status | Meaning |
|---|---|
| `COMPLETED` | The requested operation completed successfully. |
| `AWAITING_APPROVAL` | A prepared result requires user approval. |
| `NEEDS_CLARIFICATION` | Additional user information is required. |
| `FAILED` | The operation could not be completed. |

These statuses describe workflow outcomes, not AI provider response states.

### 11.1 Provider errors

AI Provider Integration handles provider communication errors and returns appropriate failures to the calling workflow.

Examples include:

- Authentication failure.
- Invalid model configuration.
- Rate limits.
- Provider unavailability.
- Request timeout.
- Invalid model response.

The application must not treat a failed model request as a successful business operation.

### 11.2 Invalid structured output

Structured model responses must be validated in Java.

If a response is missing required fields or violates the expected structure:

- Do not persist invalid results.
- Return a meaningful workflow error.
- Allow the user or workflow to retry when appropriate.

### 11.3 Retrieval failures

If semantic retrieval fails, the application must not silently present an empty result as proof that no relevant knowledge exists.

The workflow should distinguish between:

- No matching records found.
- Retrieval operation failed.
- Invalid retrieval parameters.

The AI Agent should communicate these outcomes accurately.

## 12. MVP scope and exclusions

The following are intentionally excluded:

- Multiple AI agents.
- Multi-agent orchestration.
- Persistent conversation memory.
- Persistent request-response history.
- Custom agent execution frameworks.
- Custom tool registries and schema engines.
- A separate vector database.
- Multiple embedding providers.
- User-selectable embedding models.
- Automatic embedding-model migration.
- Independent workflow-engine infrastructure.

The implementation should use Spring AI capabilities directly and introduce additional abstractions only when a concrete requirement justifies them.

## 13. Implementation principles

- Use Java 25 and Spring AI 2.0.2.
- Use one internal AI Agent.
- Use Spring AI `ChatClient` for agent reasoning and response generation.
- Use Spring AI `@Tool` for agent-accessible application operations.
- Keep `@Tool` methods limited to delegating to Application Services.
- Keep prompts with their owning agent or workflow.
- Use Gemini and Groq for chat.
- Use Gemini `gemini-embedding-001` for all embeddings.
- Use 3072 dimensions consistently.
- Use PostgreSQL and pgvector for semantic retrieval.
- Keep relational records as the source of truth.
- Apply relational filters alongside vector similarity where required.
- Keep embedding generation and persistence consistent with transaction requirements.
- Capture immutable runtime configuration at the beginning of each request.
- Do not persist conversation history in the MVP.
- Avoid unnecessary custom AI frameworks or abstractions.
