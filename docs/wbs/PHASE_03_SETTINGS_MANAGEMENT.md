# Phase 3 — Settings Management

## Phase objective

Implement persisted and runtime application settings for the active learning language and active chat provider, preserving existing values and using German (`1`) and `GEMINI` as defaults.

## Phase findings and boundaries

Phase 2 already implemented the `SettingsRepository` contract, its JPA adapter, the settings table, and persistence tests. Phase 3 reuses and verifies that functionality rather than recreating it. The remaining phase work is Settings Management behavior, Application Services runtime settings, startup default initialization, validation, setting changes, and immutable request snapshots.

MCP tools and chat provider integrations are downstream work and are not implemented in this phase. The future `get_settings` MCP contract returns language code and name, while the current codebase has no language lookup repository or service; address that integration detail when MCP/application integration is assigned.

## P3-T1 — Verify and reuse settings persistence

**Status:** Completed

**Purpose and expected outcome:** Confirm the Phase 2 settings repository supports Phase 3 use cases, then reuse it as the persistence boundary for settings operations.

**Subtasks:**

1. Review the existing contract, adapter, schema mapping, and persistence tests against Phase 3 requirements.
2. Identify any specific repository behavior needed for missing-default initialization or setting updates.
3. Make only the smallest required persistence changes, if the existing contract is insufficient.

**Dependencies:** Phase 2 database schema, repository contract, and adapter. Can proceed independently of runtime behavior.

**Expected files/components:** Existing `application/settings/SettingsRepository`, `application/settings/model/Setting`, `infrastructure/persistence/settings/SettingsRepositoryAdapter`, and their tests. Modify only if a requirement is unmet.

**Acceptance criteria:**

- Settings Management can read and save the two documented settings through the existing contract.
- Existing persistence behavior is retained.
- No duplicate settings repository or persistence abstraction is introduced.

**Recommended tests:** Existing adapter and PostgreSQL persistence tests; focused additions only if a missing behavior is found.

**Complexity:** Small.

**Completion note:** Reused the Phase 2 settings repository contract, adapter, and persistence tests. No persistence code changes were needed.

## P3-T2 — Implement Settings Management operations and validation

**Status:** Completed

**Purpose and expected outcome:** Provide the business component operations for retrieving, validating, and persisting supported settings.

**Subtasks:**

1. Add operations for reading the active learning language and chat provider.
2. Add operations for saving the active learning language and provider.
3. Validate supported language IDs (`1`, `2`) and provider values (`GEMINI`, `GROQ`).
4. Keep embedding configuration outside user-editable settings.

**Dependencies:** P3-T1. Language and provider operations can be developed independently once the repository boundary is confirmed.

**Expected files/components:** New classes under the existing settings business area (for example, `settings` operations/service and model types), plus focused unit tests. Avoid creating a new top-level architectural component.

**Acceptance criteria:**

- Only supported language IDs and provider values are accepted.
- Invalid values leave persisted settings unchanged.
- Reads and writes use `SettingsRepository`.
- The embedding provider/model is not treated as an active chat setting.

**Recommended tests:** Unit tests for supported and unsupported values, reads, and persistence delegation.

**Complexity:** Medium.

**Completion note:** Added operations to retrieve and persist active language/provider settings with supported-value validation. Focused tests passed as part of the reported 27-test run (0 failures, 0 errors, 7 skipped).

## P3-T3 — Initialize runtime settings from persistence on startup

**Status:** Completed

**Purpose and expected outcome:** Ensure runtime settings start with persisted user selections, while missing settings receive the documented defaults.

**Subtasks:**

1. On application startup, read the persisted settings.
2. Insert German (`1`) and `GEMINI` only when their respective settings are missing.
3. Preserve existing saved values.
4. Initialize runtime settings from the resulting persisted values.

**Dependencies:** P3-T2. Must be completed before relying on runtime settings in request processing.

**Expected files/components:** Application startup wiring and runtime settings management in Application Services; startup and service tests.

**Acceptance criteria:**

- A clean database initializes active language to German and provider to Gemini.
- Existing saved values are not overwritten at startup.
- Runtime settings reflect persisted values after startup.

**Recommended tests:** Unit tests for missing and existing settings; PostgreSQL-backed startup or service integration coverage where the current test setup supports it.

**Complexity:** Medium.

**Completion note:** Startup initialization now reads defaults from typed `application.yml` configuration, inserts only missing settings, preserves existing selections, and initializes runtime values. Settings test fixtures were corrected; focused SettingsManagementTest later passed (8 tests, 0 failures, 0 errors, 0 skipped) after configuring Mockito as a Java agent in Surefire.

## P3-T4 — Coordinate setting changes with runtime state and request snapshots

**Status:** Completed

**Purpose and expected outcome:** Ensure successful setting changes apply to subsequent requests while in-flight requests retain their original configuration.

**Subtasks:**

1. Add Application Services operations to change the active language and provider.
2. Persist each change before updating runtime settings.
3. Keep the active runtime values available to application use cases.
4. Provide an immutable snapshot of relevant runtime settings at request start.
5. Verify a snapshot remains unchanged when settings change afterward.

**Dependencies:** P3-T2 and P3-T3. Can proceed independently of MCP wiring and provider implementation.

**Expected files/components:** Application Services settings/runtime classes and tests. The request snapshot should contain settings only; provider model configuration resolution belongs to Phase 4.

**Acceptance criteria:**

- Persistence failure does not change runtime settings.
- Successful changes update runtime settings only after persistence succeeds.
- A captured request snapshot is unaffected by later setting changes.
- New requests see the latest persisted and active values.

**Recommended tests:** Unit tests for persistence-before-runtime ordering, persistence failure, and snapshot immutability.

**Complexity:** Medium.

**Completion note:** Settings changes persist before replacing the immutable runtime snapshot. Persistence failures leave runtime state unchanged, and captured snapshots remain stable. The user ran the focused tests successfully.

## Phase sequencing and participation

The dependency sequence is P3-T1 → P3-.\mvnw.cmd test -Dtest=SettingsManagementTestT2 → P3-T3 → P3-T4. Within P3-T2, language and provider operations can be implemented independently. P3-T4 provides a learning opportunity around immutable request snapshots. No AI prompt or model implementation is included in this phase.

## Explicitly out of scope

- MCP tool implementation (`get_settings`, `change_active_language`, and `change_active_ai_provider`).
- Gemini/Groq integrations, model configuration, and provider resolution (Phase 4).
- Embedding provider selection or changes.
- Language catalog expansion, new settings, or a new architectural component.

## Phase completion notes

- All four approved tasks were reviewed and accepted by the user.
- The Settings Management repository implementation from Phase 2 was reused without duplicate persistence code.
- The Maven Wrapper and Surefire Mockito Java-agent configuration enabled focused test execution in this environment.
- The user confirmed the P3-T4 focused test run completed successfully.
