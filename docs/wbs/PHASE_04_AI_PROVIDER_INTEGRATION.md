# Phase 4 — AI Provider Integration

## Phase objective

Implement the AI Provider Integration boundary for Gemini and Groq chat and Gemini embeddings, with provider/model configuration externalized from business logic. Reuse Phase 3 runtime provider settings and preserve the rule that embeddings always use Gemini independently of the selected chat provider.

## Phase findings and boundaries

- Phase 1 added Spring AI 2.0.2 and the MCP STDIO starter. Phase 2 added 3072-dimensional vector storage and persistence contracts. Phase 3 added persisted `GEMINI`/`GROQ` chat-provider settings and `RuntimeSettingsSnapshot`.
- The existing runtime snapshot captures the active provider and language. Phase 4 must use the captured provider for the entire request and resolve the model configuration without adding model names to database settings.
- No provider-specific Spring AI dependencies or AI integration classes existed when the phase was planned. Phase 4 adds the required provider starters and configuration, then the integration classes.
- Gemini embeddings use `gemini-embedding-001` with 3072 dimensions. Chat provider selection must not change embedding provider or model.
- AI Provider Integration executes requests and handles provider communication errors. It does not own workflow prompts, document-analysis result models, persistence, or business workflows.
- The user will implement the phase tasks directly as a learning exercise. The assistant provides file/class structure, Spring AI guidance, and code review/pair-programming support. No implementation task starts until the user assigns it.

## P4-T1 — Add provider dependencies and external configuration

**Status:** Completed

**Purpose and expected outcome:** Add the Spring AI provider starters and configure chat and embedding models through externalized application properties and environment-provided credentials.

**Subtasks:**

1. Add the Google GenAI chat, Google GenAI embedding, and OpenAI-compatible chat starters under the existing Spring AI 2.0.2 BOM.
2. Configure Gemini and Groq model names outside database settings.
3. Configure the Groq OpenAI-compatible endpoint and provider options needed by the chosen model.
4. Configure Gemini embedding selection, `gemini-embedding-001`, and 3072 dimensions.
5. Reference API credentials through environment variables and keep secret values out of tracked files.
6. Configure `ChatClient.Builder` auto-configuration consistently with the planned explicit multi-model selection.
7. Resolve configuration or dependency issues without changing the established provider/model decisions.

**Dependencies:** Phase 1 Spring AI BOM/dependency setup; Phase 3 provider enum and runtime settings. No later phase is required.

**Expected files/components:** `pom.xml`; `src/main/resources/application.yml`; optionally the local configuration example if its setup guidance needs to explain provider environment variables. No Java integration classes are required for this task.

**Acceptance criteria:**

- Spring AI 2.0.2 provider starters resolve through the existing BOM.
- Gemini chat, Groq chat, and Gemini embedding models are configured through application configuration.
- The embedding model is `gemini-embedding-001` and produces the configured 3072-dimensional vectors.
- Credentials are environment-provided and are not committed or exposed in logs.
- Provider/model configuration is not stored in the database.
- The application remains buildable with the configured dependencies.

**Recommended tests:** Maven dependency-tree resolution; Maven test/package build; Spring configuration/startup check with required environment variables and the configured database. Do not make live AI calls solely to test property binding.

**Complexity:** Medium.

**Participation:** User implements the dependency and configuration changes. The assistant explains Spring AI auto-configuration and reviews configuration when requested.

## P4-T2 — Implement provider-aware chat execution

**Status:** Completed

**Purpose and expected outcome:** Provide a small application-facing chat operation that uses the provider selected in an immutable request configuration, while isolating Gemini/Groq implementation details.

**Subtasks:**

1. Inspect the Spring AI 2.0.2 chat APIs and identify the smallest useful integration boundary for downstream application workflows.
2. Inject or otherwise access both configured provider models without putting provider-selection logic in the AI Agent or workflows.
3. Capture the active provider and its configured model at the start of each request.
4. Route the request using that captured configuration so a provider change affects later requests but not an in-flight request.
5. Keep prompts and workflow-specific behavior with their owning components.
6. Add focused tests for selection and request configuration stability.

**Dependencies:** P4-T1 and Phase 3 `RuntimeSettingsSnapshot`. Can proceed independently of P4-T3 after P4-T1.

**Expected files/components:** New AI provider chat classes under `integration/ai` and focused tests. Extend or add only the minimal immutable request-configuration type required to capture the provider/model choice.

**Acceptance criteria:**

- `GEMINI` requests use the configured Gemini chat model and `GROQ` requests use the configured Groq model.
- The provider/model choice is stable for the full request.
- Callers use an application-facing operation rather than provider-specific APIs.
- No workflow prompt, business operation, persistence behavior, or agent orchestration is added to this component.

**Recommended tests:** Unit tests with mocked Spring AI chat models for each provider; tests showing a captured request configuration remains unchanged after the runtime provider changes.

**Complexity:** Large.

**Participation:** User implements this AI-facing task. Pair-programming focus: `ChatModel`/`ChatClient`, provider selection, Spring dependency injection, and immutable request snapshots.

## P4-T3 — Implement Gemini embedding generation

**Status:** Completed

**Purpose and expected outcome:** Expose Gemini embedding generation through the AI integration boundary and maintain the fixed model/dimension contract independently of chat provider settings.

**Subtasks:**

1. Use Spring AI's `EmbeddingModel` API and configured Google GenAI embedding implementation.
2. Add a small application-facing embedding operation for downstream components.
3. Validate the returned vector dimensions against 3072 and return a clear failure if the provider response violates the contract.
4. Ensure active chat-provider changes cannot switch embedding provider or model.
5. Add focused unit tests without external API calls.

**Dependencies:** P4-T1. Independent of P4-T2 after provider dependencies/configuration are available.

**Expected files/components:** New embedding integration class under `integration/ai` and focused unit tests. No embedding persistence or lifecycle classes.

**Acceptance criteria:**

- Embeddings use Google GenAI and `gemini-embedding-001` regardless of active chat provider.
- The generated vector has 3072 dimensions or the operation fails clearly.
- The operation does not persist vectors or decide when embeddings should be generated.

**Recommended tests:** Unit tests with a mocked `EmbeddingModel` for successful vector output, incorrect dimensions, and provider failure. A live-provider smoke check may be performed when credentials are available, but must not replace unit coverage.

**Complexity:** Medium.

**Participation:** User implements this AI-facing task. Pair-programming focus: embedding model abstractions, vector dimensions, and separation of generation from persistence.

## P4-T4 — Enable structured chat output for workflow callers

**Status:** Completed

**Purpose and expected outcome:** Ensure downstream workflows can request structured model output using Spring AI capabilities, without moving workflow schemas or prompts into AI Provider Integration.

**Subtasks:**

1. Identify the Spring AI 2.0.2 structured-output approach supported by the chat integration.
2. Expose only the generic capability needed by callers to request structured output.
3. Keep domain output types, prompts, interpretation, and validation with the owning workflow.
4. Verify behavior with representative valid and malformed responses.

**Dependencies:** P4-T2. Workflow-specific use and validation occur in later assigned tasks, especially Phase 9.

**Expected files/components:** Chat integration from P4-T2 and focused tests; add no separate framework or speculative abstraction.

**Acceptance criteria:**

- Callers can request structured output through Spring AI-supported APIs.
- Provider integration owns no document-analysis prompt or domain-specific schema.
- Missing or malformed output is not reported as a successful structured result.

**Recommended tests:** Tests using representative valid, incomplete, and malformed responses, without provider credentials.

**Complexity:** Medium.

**Participation:** User implements this AI-facing capability with pair-programming support. Focus on Spring AI structured output and the boundary between serialization and domain validation.

## P4-T5 — Standardize provider failures and verify the integration boundary

**Status:** Completed

**Purpose and expected outcome:** Ensure downstream callers receive consistent, safe failures and verify the integrated chat and embedding boundary.

**Subtasks:**

1. Handle authentication, invalid configuration, rate limits, timeouts, provider unavailability, and invalid responses as failures.
2. Ensure credentials and sensitive configuration are absent from logs and returned errors.
3. Verify provider dispatch, embedding dimension enforcement, and structured-output failure behavior together.
4. Document any live-provider verification that requires user credentials.

**Dependencies:** P4-T2, P4-T3, and P4-T4.

**Expected files/components:** AI integration error handling and focused tests under the existing AI integration ownership. No generic retry framework or workflow engine.

**Acceptance criteria:**

- Provider failures cannot be mistaken for successful AI operations.
- Errors are actionable and do not expose credentials.
- Automated tests cover key success and failure paths without external API calls.
- Optional live-provider results are reported separately from automated test results.

**Recommended tests:** Unit tests for error mapping/redaction and an integrated Spring test for provider bean wiring; optional live Gemini/Groq smoke checks when configured.

**Complexity:** Medium.

**Participation:** User implements test and error-handling changes with assistant review/pairing as requested.

## Phase sequencing and parallel work

The main sequence is **P4-T1 → P4-T2 → P4-T4 → P4-T5**. **P4-T3** depends on P4-T1 and can be implemented independently of P4-T2. P4-T5 integrates the completed capabilities. The user implements each assigned task and may ask for structure, API guidance, review, or help running tests. Do not begin a subsequent task until the user assigns it.

## Previous-phase dependencies

- **Phase 1:** Spring AI 2.0.2 BOM and Spring Boot foundation.
- **Phase 2:** PostgreSQL vector columns use 3072 dimensions; embedding persistence contracts already exist but generation does not.
- **Phase 3:** Persisted active chat provider and immutable runtime settings snapshot.

## Future work and exclusions

- Phase 5 owns vocabulary/grammar management and embedding persistence/lifecycle.
- Phase 6 owns semantic retrieval and query embedding use.
- Phase 9 owns document-analysis prompts, structured domain output, interpretation, and validation.
- Phase 11 owns the AI Agent and tool calling.
- Phase 12 owns MCP tools and transport.
- Later RAG workflows own retrieval orchestration and their prompts.
- Do not add conversation history, a custom agent framework, generic approval/workflow infrastructure, a new top-level component, additional chat/embedding providers, or model selection in database settings.

## Phase completion notes

- Phase 4 tasks P4-T1 through P4-T5 are complete and accepted by the user.
- Focused AI integration verification passed with `mvn '-Dtest=AiEmbeddingTest,AiChatClientProviderTest' test` (18 tests, no failures or errors).
- No live Gemini or Groq smoke tests were run; those remain optional and require configured credentials.
- Standardized provider exceptions intentionally omit the original provider exception as a cause to prevent sensitive provider details from appearing in returned errors or stack traces. This limits low-level diagnostic detail.
