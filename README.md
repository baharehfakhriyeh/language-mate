# LanguageMate

LanguageMate is a local-first, AI-powered language-learning assistant designed to help users learn and practice a language using their own learning materials and a persistent knowledge base.

It combines AI-driven conversations, document analysis, vocabulary and grammar management, semantic search, and Retrieval-Augmented Generation (RAG).

The application integrates with ChatGPT Desktop through the Model Context Protocol (MCP), allowing users to interact with their learning materials and knowledge base through natural language.

## Goals

- Analyse language-learning documents and extract vocabulary and grammar.
- Build a persistent, searchable knowledge base from extracted and manually added learning materials.
- Retrieve relevant vocabulary, grammar, and document content using semantic search.
- Answer questions using textbook content, saved knowledge, and general language knowledge.
- Generate explanations, examples, paragraphs, and exercises based on the user's learning materials.
- Support multiple learning languages and AI providers.
- Keep application data and processing under the user's control.

## Technology Stack

| Area                  | Technology                   |
| --------------------- | ---------------------------- |
| Programming language  | Java 25                      |
| Application framework | Spring Boot                  |
| AI framework          | Spring AI 2.0.2              |
| Relational database   | PostgreSQL                   |
| Vector storage        | pgvector                     |
| AI providers          | Google Gemini and Groq       |
| Embedding provider    | Google Gemini                |
| Integration protocol  | Model Context Protocol (MCP) |
| MCP transport         | Streamable HTTP              |
| Document source       | Google Drive                 |
| Build tool            | Maven                        |

## Architecture Overview

LanguageMate follows a modular monolith architecture. All application components run within one Spring Boot application and are organized by business responsibility.

The main components are:

- **MCP Interface:** Exposes application capabilities to MCP clients.
- **AI Agent:** Understands user requests, plans intelligent workflows, selects tools, and generates responses.
- **Application Services:** Orchestrates application use cases and coordinates business components.
- **Knowledge Management:** Manages structured vocabulary and grammar knowledge.
- **Document Processing:** Retrieves, extracts, prepares, and chunks document content.
- **Document Management:** Manages document metadata, analysis records, and document chunks.
- **Semantic Knowledge Retrieval:** Performs vector-based semantic searches with metadata filtering.
- **AI Provider Integration:** Provides chat, structured output, generation, and embedding capabilities.
- **Settings Management:** Manages persisted application settings.
- **Google Drive Integration:** Connects to Google Drive as a document source.
- **Data Access:** Implements repository interfaces using PostgreSQL and pgvector.

The application uses one internal AI Agent. Spring AI handles the tool-calling mechanism through methods annotated with `@Tool`. The agent delegates application operations through Application Services rather than accessing repositories directly.

## Main Capabilities

### Document Analysis

Users can request analysis of an entire document or selected lessons.

The application retrieves the document from Google Drive, extracts and prepares its content, and uses AI to identify vocabulary and grammar.

Analysis results remain pending until the user approves them. Approved results are persisted in the database, while rejected results are discarded.

### Vocabulary and Grammar Management

The application maintains structured vocabulary and grammar records.

Users can add, update, delete, retrieve, and search their learning knowledge. Records can be associated with their source document analysis when applicable.

### Semantic Search

LanguageMate uses Gemini embeddings and pgvector to retrieve semantically relevant vocabulary, grammar, and document chunks.

Searches can combine vector similarity with metadata filters such as learning language, word type, document, and lesson numbers.

### Retrieval-Augmented Generation (RAG)

The AI Agent can retrieve relevant textbook content and saved knowledge before answering questions.

This allows answers to incorporate the user's own learning materials rather than relying exclusively on the model's general knowledge.

### AI-Assisted Learning

LanguageMate supports AI-driven learning workflows, including:

- Answering language questions.
- Explaining grammar with examples.
- Generating paragraphs using saved vocabulary.
- Creating exercises.
- Combining textbook content with general language knowledge.

## Data and Persistence

PostgreSQL is the primary database, with pgvector used for embedding storage and similarity search.

The application persists learning knowledge, document metadata, analysis records, document chunks, embeddings, and application settings.

Conversation history is not persisted in the MVP. Pending document analyses are held temporarily in application memory and are lost if the application restarts before approval.

Original documents remain in Google Drive.

## AI Providers

LanguageMate supports Google Gemini and Groq for AI-powered operations.

Users can select the active chat AI provider through application settings. Gemini is the single embedding provider for all supported knowledge types, regardless of the selected chat provider.

API credentials are supplied through local configuration or environment variables and must not be committed to version control.

## Run as an MCP Streamable HTTP server

LanguageMate uses Spring AI MCP over Streamable HTTP at `http://127.0.0.1:<configured-port>/mcp`. The server binds to loopback and validates request Host and browser Origin values. Configure the port with Spring Boot's `server.port` property (the value in `src/main/resources/application.yml` or a local override); use that same configured port in the MCP client URL. Application logs are written to `%USERPROFILE%/.languagemate/logs/language-mate.log`.

### Prepare the local environment

- Build the runnable JAR from the project directory with `mvn -DskipTests package`. Stop any running LanguageMate instance first so it releases the JAR file.
- Set `GEMINI_API_KEY` and `GROQ_API_KEY` in the LanguageMate server process environment. The Gemini key is also used for embeddings.
- Configure PostgreSQL at the URL and credentials in `src/main/resources/application.yml` (or provide local overrides).
- Place the Google Drive OAuth client file at `%USERPROFILE%/.languagemate/credentials/google-drive-client-secret.json`; the application stores OAuth tokens in the adjacent `google-drive-tokens` directory.
- Ensure the configured Google Drive folder ID is correct, using `LANGUAGEMATE_GOOGLE_DRIVE_FOLDER_ID` to override the default.

### Start LanguageMate

Start the server from a terminal in the project directory and keep it running:

```powershell
java -jar target/language-mate-0.0.1-SNAPSHOT.jar
```

The MCP endpoint is `http://127.0.0.1:<configured-port>/mcp`. Set `GEMINI_API_KEY`, `GROQ_API_KEY`, and optionally `LANGUAGEMATE_GOOGLE_DRIVE_FOLDER_ID` in the server process environment before starting it. Never include API keys or OAuth secrets in logs or reports.

### Configure an MCP client

Configure the client to connect using Streamable HTTP at `http://127.0.0.1:<configured-port>/mcp`, replacing `<configured-port>` with the value configured for `server.port`. For Claude Code, add an HTTP server entry to `.mcp.json` and replace `YOUR_CONFIGURED_PORT` with that value:

```json
{
  "mcpServers": {
    "languagemate": {
      "type": "http",
      "url": "http://127.0.0.1:YOUR_CONFIGURED_PORT/mcp"
    }
  }
}
```

The same local prerequisites above apply, including the Google Drive OAuth client file if you use Drive-backed tools. Configure database credentials and API keys in the LanguageMate process environment, not the MCP client entry.

### Manual MCP interaction checks

Use an MCP client after it connects and lists its tools. Do not include credentials or sensitive document contents in prompts or reports.

1. **Agent request:** Call `process_request` with a request that needs clarification (for example, ask it to analyze a document without naming the document or scope). If the required AI/Drive services are configured, optionally test a request that prepares an analysis for approval; stop before approving it unless you intend to persist it. Report the outcome, response, whether a `pendingAnalysisId` was returned, and any error.
2. **Direct operation:** Call `get_settings`. If checking document metadata, provide the exact full filename, including its extension; a partial value such as `German` should return no documents. If a valid pending analysis is available, call `approve_analysis` or `reject_analysis` with its `pendingAnalysisId`. Report the operation and outcome; if no pending analysis is available, say so rather than creating data just for this check.
3. **Failure behavior:** Call `reject_analysis` with a clearly nonexistent ID such as `missing-test-id`. Expect a clear not-found/validation response without a stack trace or sensitive details. Report the response text and whether it exposed internal details.

For any failure, include the exact client error and relevant LanguageMate log output with secrets removed. Manual interaction results are not considered verified until reported.

Phase 14 manual MCP checks have been reported successful: the configured client connected and listed tools, direct settings and agent request calls worked, and an invalid pending-analysis ID returned a clear failure without exposing internal details.

## Project Status

Phases 1–14 are implemented and verified. The full Maven test suite, PostgreSQL integration profile, package build, configured AI checks, and user-run MCP interaction checks have been reported successful. The approved Phase 14 WBS records the detailed verification scope and results, including a vocabulary retrieval flow deferred to a future phase.

## Documentation

Detailed project documentation:

- [Requirements](docs/REQUIREMENTS.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Database Design](docs/DATABASE_DESIGN.md)
- [AI and RAG](docs/AI_AND_RAG.md)
- [MCP Design](docs/MCP_DESIGN.md)
- [Implementation Plan](docs/IMPLEMENTATION_PLAN.md)

Development-agent instructions are maintained in `AGENTS.md`.

## License

License information will be added when the project license is selected.
