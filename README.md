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
| MCP transport         | STDIO                        |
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

## Run as an MCP STDIO server

LanguageMate uses Spring AI MCP over STDIO. The default configuration enables STDIO, disables the Spring Boot banner, and sends application logs to `%USERPROFILE%/.languagemate/logs/language-mate.log` so protocol output on standard output remains available to the MCP client.

### Prepare the local environment

- Build the runnable JAR from the project directory with `mvn -DskipTests package`.
- Set `GEMINI_API_KEY` and `GROQ_API_KEY` in the environment inherited by the MCP client. The Gemini key is also used for embeddings.
- Configure PostgreSQL at the URL and credentials in `src/main/resources/application.yml` (or provide local overrides).
- Place the Google Drive OAuth client file at `%USERPROFILE%/.languagemate/credentials/google-drive-client-secret.json`; the application stores OAuth tokens in the adjacent `google-drive-tokens` directory.
- Ensure the configured Google Drive folder ID is correct, using `LANGUAGEMATE_GOOGLE_DRIVE_FOLDER_ID` to override the default.

### Configure ChatGPT Desktop

In ChatGPT Desktop's MCP server settings, add a local server with:

- **Command:** `java`
- **Arguments:** `-jar`, followed by the absolute path to `target/language-mate-0.0.1-SNAPSHOT.jar`
- **Environment:** `GEMINI_API_KEY`, `GROQ_API_KEY`, and optionally `LANGUAGEMATE_GOOGLE_DRIVE_FOLDER_ID`
- **Working directory:** the project directory (only needed if using a relative JAR path)

Restart or reconnect the server after saving its settings. Keep standard output reserved for MCP communication; diagnostic logs are written to the LanguageMate log file. Never include API keys or OAuth secrets in logs or reports.

### Configure Claude Code

Add the following entry to Claude Code's MCP configuration. Replace the API key placeholders with valid keys; keep the real values in your local configuration and do not commit them. Set the PostgreSQL username and password to the credentials for your local database.

```json
{
  "mcpServers": {
    "languagemate": {
      "command": "java",
      "args": [
        "-jar",
        "D:\\JavaPrj\\Fkhr-WS\\language-mate\\target\\language-mate-0.0.1-SNAPSHOT.jar"
      ],
      "env": {
        "SPRING_DATASOURCE_URL": "jdbc:postgresql://localhost:5432/language_mate_test",
        "SPRING_DATASOURCE_USERNAME": "<your-postgres-username>",
        "SPRING_DATASOURCE_PASSWORD": "<your-postgres-password>",
        "GEMINI_API_KEY": "<your-gemini-api-key>",
        "GROQ_API_KEY": "<your-groq-api-key>"
      }
    }
  }
}
```

After saving the configuration, restart or reload Claude Code's MCP servers and confirm that LanguageMate connects and lists its tools. The same local prerequisites above apply, including the Google Drive OAuth client file if you use Drive-backed tools.

### Manual MCP interaction checks

Use Claude Code or ChatGPT Desktop after the server connects and lists its tools. Do not include credentials or sensitive document contents in prompts or reports.

1. **Agent request:** Call `process_request` with a request that needs clarification (for example, ask it to analyze a document without naming the document or scope). If the required AI/Drive services are configured, optionally test a request that prepares an analysis for approval; stop before approving it unless you intend to persist it. Report the outcome, response, whether a `pendingAnalysisId` was returned, and any error.
2. **Direct operation:** Call `get_settings`. If checking document metadata, provide the exact full filename, including its extension; a partial value such as `German` should return no documents. If a valid pending analysis is available, call `approve_analysis` or `reject_analysis` with its `pendingAnalysisId`. Report the operation and outcome; if no pending analysis is available, say so rather than creating data just for this check.
3. **Failure behavior:** Call `reject_analysis` with a clearly nonexistent ID such as `missing-test-id`. Expect a clear not-found/validation response without a stack trace or sensitive details. Report the response text and whether it exposed internal details.

For any failure, include the exact client error and relevant LanguageMate log output with secrets removed. Manual interaction results are not considered verified until reported.

## Project Status

The project is in the architecture and documentation phase. Implementation will follow the documented architecture, requirements, database design, and development plan.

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
