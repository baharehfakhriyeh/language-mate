# Phase 2 — Database and Persistence

**Status:** Completed; all Phase 2 tasks were implemented, verified, and approved.

**Objective:** Establish PostgreSQL and pgvector persistence, create the agreed schema, and implement component-owned repository contracts with Data Access adapters. This phase does not implement business workflows or approval orchestration.

## P2-T1 — Configure PostgreSQL persistence dependencies and connection settings

**Status:** Completed
**Purpose and expected outcome:** Add the dependencies and configuration needed to connect to PostgreSQL, run Flyway migrations, and validate the schema through JPA.

**Subtasks:**

1. Inspect the existing Maven and Spring configuration.
2. Add only the required PostgreSQL, Spring Data JPA, Flyway, and pgvector support.
3. Configure database connection settings through externalized local configuration or environment variables.
4. Configure Hibernate to validate the schema rather than generate or update it.
5. Decide how local development and database integration tests will obtain PostgreSQL with pgvector.

**Dependencies:** None. This establishes the foundation for P2-T2 through P2-T5.

**Expected files/components:** Modify `pom.xml` and `src/main/resources/application.yml`; optionally add a local-only configuration file or test database setup, depending on the chosen approach.

**Acceptance criteria:**

- The application can be configured to connect to PostgreSQL without committing credentials.
- Flyway and JPA are configured consistently with the documented design.
- Hibernate does not modify the schema.
- The pgvector extension can be used by migrations and persistence code.

**Recommended tests:** Verify dependency resolution and application startup against a PostgreSQL/pgvector instance with schema validation enabled.

**Complexity:** Medium.

**Participation / decisions:** Review how PostgreSQL/pgvector will be supplied for local development and integration tests—for example, an existing local service or a containerized test database.

**Implementation record:** Added Spring Data JPA, the PostgreSQL JDBC driver, Spring Boot's Flyway starter, and Flyway PostgreSQL support using Spring Boot dependency management. Added Hibernate schema validation. The user chose Spring Boot profiles for local configuration: shared settings remain in `application.yml`, `local` is the default profile, and datasource settings live in the ignored root-level `application-local.yml`; a placeholder-only `application-local.example.yml` is committed. `.env` and local configuration are ignored. No config dependency was added. pgvector 0.8.7 was compiled for PostgreSQL 18.6 and enabled by the administrator in `language_mate`. The user reviewed and approved the task.

## P2-T2 — Create the initial schema and stable reference data

**Status:** Completed
**Purpose and expected outcome:** Use Flyway to create all Phase 2 tables, constraints, relationships, and documented indexes, along with stable language and word-type reference data.

**Subtasks:**

1. Translate the table definitions in `DATABASE_DESIGN.md` into versioned migrations.
2. Create the language, word type, vocabulary, grammar, document, analysis, chunk, settings, and embedding tables.
3. Add identity columns, foreign keys, uniqueness rules, nullability, defaults, and timestamp columns.
4. Enable pgvector and use `VECTOR(3072)` for all embedding columns.
5. Seed German (`1`) and English (`2`) without changing their fixed IDs.
6. Seed the initial word types.
7. Add the documented relational and filtering indexes; assess optional lesson-array indexes against the documented query needs.
8. Apply the documented deletion behavior: document deletion cascades to analyses and chunks; vocabulary and grammar survive analysis deletion with `analysis_id` set to `NULL`.

**Dependencies:** P2-T1. Can be authored independently of P2-T3 after the schema mapping conventions are agreed.

**Expected files/components:** Create versioned migration scripts under `src/main/resources/db/migration/`.

**Acceptance criteria:**

- A clean database can be migrated to the full documented schema.
- Language IDs remain fixed, and word types are available as reference data.
- Constraints enforce the specified uniqueness, required word type, and foreign-key behavior.
- Embedding columns have dimension 3072.
- Migrations preserve stable reference IDs and values.

**Recommended tests:** Apply migrations to a clean PostgreSQL/pgvector database; verify tables, constraints, reference rows, vector dimensions, and deletion behavior.

**Complexity:** Large.

**Participation / decisions:** The design describes example word types but leaves the exact initial list open. Review that list before it is seeded. Also review any proposed index beyond the documented initial indexes.

**Implementation record:** Created `V1__initial_schema.sql` with all ten documented tables, constraints, foreign keys, deletion rules, relational indexes, and `VECTOR(3072)` columns. Seeded German (ID 1), English (ID 2), and the approved word types `NOUN`, `VERB`, `ADJECTIVE`, `ADVERB`, and `EXPRESSION`. Added GIN indexes for lesson-number arrays because documented lesson filters use array-overlap queries. Deferred approximate vector indexes pending query/operator selection; the schema stores full 3072-dimensional `vector` values. Did not seed settings because Phase 3 initializes missing defaults without overwriting saved values. Created the local PostgreSQL role `fkhr` and database `language_mate`; enabled pgvector 0.8.7 as administrator. Added the missing Spring Boot Flyway auto-configuration starter after the first app start exposed it. Verified schema, seeds, vector dimensions, Hibernate startup, constraints, and deletion behavior with rolled-back fixtures. The user reviewed and approved the task.

## P2-T3 — Define persistence mappings and component-owned repository contracts

**Status:** Completed
**Purpose and expected outcome:** Represent the schema in the persistence layer and define repository interfaces under the components that own the data, without adding business workflows.

**Subtasks:**

1. Map relational tables to persistence entities or records using the existing package structure.
2. Map PostgreSQL arrays and timestamps according to the design (`List<String>`, `List<Integer>`, and `Instant` where applicable).
3. Resolve the persistence mapping needed for pgvector columns while preserving the specified type and dimension.
4. Define repository interfaces within their owning components:
   - Knowledge Management: vocabulary, grammar, and their embedding persistence.
   - Document Management: documents, analyses, and chunks.
   - Settings Management: settings.
   - Semantic Knowledge Retrieval: semantic-search repository contracts.
5. Keep database-specific implementations and query details out of those owning interfaces.
6. Avoid adding use-case services, approval logic, or speculative abstractions.

**Dependencies:** P2-T2 for final schema shape; can proceed in parallel with P2-T2 on initial mapping review. P2-T4 depends on the repository contracts and mappings.

**Expected files/components:** Create persistence mappings in the relevant business and Data Access packages under `src/main/java/com/fkhr/languagemate/`; exact class placement should follow the existing package conventions.

**Acceptance criteria:**

- Mappings match the migrated schema and documented relationships.
- Repository interfaces reside with their owning components.
- Semantic-search contracts are owned by Semantic Knowledge Retrieval.
- No business workflow or transaction orchestration is placed in Data Access.
- No additional top-level architectural component is introduced.

**Recommended tests:** Add focused mapping tests where useful; verify Spring Data can construct repositories and Hibernate schema validation succeeds against the migrated database.

**Complexity:** Large.

**Participation / technical learning:** Review how JPA mappings handle PostgreSQL arrays and how pgvector is represented or queried while retaining the documented Spring Data JPA/custom SQL boundary.

**Implementation record:** Added component model records and plain repository contracts for Knowledge Management, Document Management, Settings Management, and Semantic Knowledge Retrieval. Added Hibernate entity mappings for all ten migrated tables, including PostgreSQL arrays, `Instant` timestamps, one-to-one embedding rows, database-owned identity values, and 3072-dimensional pgvector columns using Hibernate's vector module. Database-generated creation timestamps are mapped as insert-generated values so PostgreSQL remains the source of the defaults. Added a PostgreSQL-backed integration test that persists and reloads arrays, timestamps, and vectors in a rollback-scoped transaction. Spring Boot startup with Hibernate `ddl-auto: validate` confirms the mappings match the migrated schema. `mvn verify` passed on Java 25 with one integration test run. Repository adapters were implemented in P2-T4; contracts remain independent of Spring Data and JPA. The user reviewed and approved the task.

## P2-T4 — Implement Data Access repository adapters

**Status:** Completed
**Purpose and expected outcome:** Implement the owning components’ repository contracts using Spring Data and database-specific SQL where required.

**Subtasks:**

1. Implement relational persistence adapters for vocabulary, grammar, documents, analyses, chunks, and settings.
2. Implement associated embedding persistence for vocabulary and grammar.
3. Implement the semantic-search repository adapters and vector query foundations required by the owned contracts.
4. Ensure adapter operations respect declared foreign keys and cascades.
5. Keep transaction boundaries for future application workflows out of these adapters unless a repository operation specifically requires one.
6. Avoid implementing semantic retrieval workflows or embedding generation, which belong to later phases.

**Dependencies:** P2-T3. Parts can be implemented independently by data ownership area once mappings and contracts are stable.

**Expected files/components:** Create Data Access repository implementations under `src/main/java/com/fkhr/languagemate/infrastructure/persistence/`, plus any narrowly scoped SQL/query support needed for pgvector.

**Acceptance criteria:**

- Each Phase 2 repository contract has a functioning persistence implementation.
- Basic relational save and retrieval operations work for the documented records.
- pgvector columns can be persisted and semantic-query adapters can execute the required vector SQL.
- Data Access contains no business workflow logic.
- No embedding generation or approval lifecycle is implemented.

**Recommended tests:** Repository integration tests for basic persistence, relationship behavior, uniqueness constraints, arrays, timestamps, and vector persistence/query execution.

**Complexity:** Large.

**Participation / decisions:** Review the semantic repository contracts and SQL together. The database design leaves vector index type and operator class to be selected after confirming the similarity metric and pgvector version; avoid adding a vector index until that choice is evidenced.

**Implementation record:** Implemented all component-owned persistence contracts through adapters in `infrastructure.persistence.knowledge`, `.document`, `.settings`, and `.semantic`, with internal Spring Data repositories separated into their package-level `repository` subpackages. Entity/model conversions remain in the adapters; JPA entities stay in `infrastructure.persistence.entity`. Added PostgreSQL semantic queries consistently using cosine distance (`<=>`) and ascending distance order, applying the documented optional relational filters. Centralized vector dimension validation, finite-value validation, cosine ordering SQL, and positive-limit validation. Documented `vector_cosine_ops` for future vector indexes; no vector index was created. Organized tests under the equivalent persistence ownership tree, separating unit tests from ownership-specific integration tests; schema mapping integration remains at the persistence root. The suite covers adapter conversions, query validation, CRUD/filter behavior, embedding insert/update, cosine ranking for all three search types, timestamps/arrays/vectors, and database deletion rules. `mvn verify` passed against local PostgreSQL/pgvector: 19 tests, 0 failures/errors/skips. The user reviewed and approved the task.

## P2-T5 — Verify migrations and repository behavior with PostgreSQL integration tests

**Status:** Completed  
**Purpose and expected outcome:** Demonstrate that migrations and repository adapters behave correctly against PostgreSQL with pgvector, including important integrity and deletion rules.

**Subtasks:**

1. Establish a repeatable integration-test database setup based on the decision in P2-T1.
2. Test Flyway migration from a clean database and Hibernate schema validation.
3. Test repository persistence and retrieval for each ownership area.
4. Test uniqueness and required-field constraints.
5. Test document/analysis/chunk cascade behavior and preservation of vocabulary, grammar, and their embeddings.
6. Test persistence and retrieval behavior for 3072-dimensional vectors.
7. Record any limits or findings that affect later phases without expanding Phase 2 scope.

**Dependencies:** P2-T1 through P2-T4.

**Expected files/components:** Create integration tests under `src/test/java/` and test configuration or fixtures under `src/test/resources/`; adjust production persistence code only to fix Phase 2 defects uncovered by verification.

**Acceptance criteria:**

- A clean PostgreSQL/pgvector database migrates successfully.
- Repository tests exercise the real database behavior relevant to schema and adapters.
- Required constraints and deletion rules are verified.
- Hibernate validates the migrated schema.
- Test results and any unrun checks are reported accurately.

**Recommended tests:** Maven test/verify with the PostgreSQL integration-test profile or equivalent repeatable setup.

**Complexity:** Medium.

**Implementation record:** Added the `postgres-integration` Maven profile and test-only configuration for the dedicated `language_mate_test` database and `languagemate_test` schema. Added integration tests for clean Flyway migration, stable seed data, all ten tables, vector dimensions, Hibernate validation, repository persistence/retrieval, constraints, cosine search, and deletion rules. The migration test verifies it is connected to `language_mate_test` before cleaning only `languagemate_test`, leaving the administrator-enabled pgvector extension in `public` untouched. The local profile configuration is loaded from the root-level ignored `application-local.yml`; the committed example contains placeholders only. Verified `language_mate_test` exists and pgvector is enabled. `mvnw.cmd -Dmaven.repo.local=target/m2repo -Ppostgres-integration verify` passed on Java 25: 21 tests, 0 failures, 0 errors, 0 skipped; the test also confirmed `local` is the default profile and the application context starts with Hibernate validation. The user approved P2-T5 and confirmed Phase 2 is finished.

## Task relationships and review points

P2-T1 enables the remaining work. P2-T2 and the initial mapping work in P2-T3 can proceed independently once conventions are settled. P2-T4 follows the contracts and mappings; P2-T5 verifies the assembled phase.

Decisions for review are the local/test PostgreSQL setup, the initial word-type seed list, and the pgvector mapping/query approach and similarity index choices. The pgvector and JPA portions are the main technical learning opportunities. No AI prompts, model calls, or embedding generation are part of this phase; embeddings are only stored and queried as persistence data.
