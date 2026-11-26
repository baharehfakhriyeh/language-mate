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
