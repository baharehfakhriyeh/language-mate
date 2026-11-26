# Phase 1 — Project Foundation

**Status:** Approved WBS; task progress is tracked below.

**Objective:** Create a runnable Java 25 Spring Boot application with the agreed single-module structure and the foundation needed for later phases. This WBS stays within Phase 1; it does not add business features or pre-create empty packages.

## P1-T1 — Establish the Maven and Spring Boot project baseline

**Status:** Completed  
**Purpose and expected outcome:** Make the repository build as one Spring Boot Maven application using Java 25.

**Subtasks:**

1. Inspect the existing `pom.xml` and preserve reusable configuration.
2. Configure Java 25 compilation and the Spring Boot build setup.
3. Select a Spring Boot version compatible with the required Java and Spring AI versions.
4. Keep the project as one Maven module.

**Dependencies:** None. This is the foundation for P1-T2 through P1-T5.

**Expected files/components:** Modify the root `pom.xml`.

**Acceptance criteria:**

- Maven recognizes a single application module.
- The project compiles for Java 25.
- Spring Boot build configuration is present and compatible with the project’s required stack.

**Recommended tests:** Run the Maven compile/package lifecycle and confirm the configured Java version.

**Complexity:** Medium.

**Participation / decisions:** Spring Boot 4.1.3 was selected by the user. Maven coordinates are `com.fkhr:language-mate`. The Java package root will combine the group ID and artifact name as `com.fkhr.languagemate`; use YAML for application configuration in P1-T3.

**Implementation record:** Maven `test` and `package` lifecycles passed on Java 25. The package run skipped Spring Boot repackaging because the application entry point is assigned to P1-T4. No test sources existed at this task's completion. The user proceeded to P1-T2 after receiving the implementation report.

## P1-T2 — Add Spring AI and MCP STDIO dependencies

**Status:** Completed  
**Purpose and expected outcome:** Establish the declared AI and MCP integration dependencies without implementing agent behavior or MCP tools.

**Subtasks:**

1. Add Spring AI 2.0.2 dependency management and only the required starter dependencies.
2. Add the MCP STDIO server starter for the selected Spring AI MCP integration.
3. Confirm the dependency set supports Java 25 and the Spring Boot baseline from P1-T1.
4. Avoid adding provider-specific behavior, tools, prompts, or other future-phase functionality.

**Dependencies:** P1-T1. Review independently after the Maven baseline is established.

**Expected files/components:** Modify `pom.xml`.

**Acceptance criteria:**

- Spring AI dependencies resolve at version 2.0.2.
- The selected MCP STDIO integration dependency resolves.
- No unnecessary dependencies or additional modules are introduced.

**Recommended tests:** Run Maven dependency resolution and compile the application.

**Complexity:** Medium.

**Participation / AI learning:** Review the MCP starter choice and dependency setup together. AI workflow or agent implementation is outside this task.

**Implementation record:** The Spring AI BOM resolved at 2.0.2, and `spring-ai-starter-mcp-server` plus its Spring AI transitive modules resolved at 2.0.2. Maven dependency-tree, test, and package lifecycles passed on Java 25; no test sources existed yet. Package repackaging was skipped because P1-T4 had not added the application entry point. The user proceeded to P1-T3 after receiving the implementation report.

## P1-T3 — Establish safe local configuration and logging defaults

**Status:** Completed  
**Purpose and expected outcome:** Provide a clear place for environment-specific configuration while keeping credentials out of version control.

**Subtasks:**

1. Configure the default application profile and local overrides in line with existing configuration conventions.
2. Set up basic, useful logging defaults.
3. Add ignore rules for local configuration, credentials, and generated/build output.
4. Keep secrets external to committed configuration; do not add real credentials.

**Dependencies:** P1-T1. May proceed independently of P1-T2 once configuration conventions are settled.

**Expected files/components:** Create `src/main/resources/application.yml`, support a local-only `application-local.yml` override, and create the root `.gitignore`.

**Acceptance criteria:**

- Default configuration loads without requiring credentials for later-phase services.
- Local-only configuration and generated files are excluded from Git.
- No credentials or secrets are committed.

**Recommended tests:** Start with the default profile and verify configuration loads; inspect Git status to confirm local-only files are ignored.

**Complexity:** Small.

**Implementation record:** `application.yml` selects the `local` default profile, enables MCP STDIO, and routes INFO logs to a file under the user home directory with console logging disabled. During P1-T4 startup verification, the Spring Boot banner was also disabled so it would not write to the MCP protocol's stdout channel. The root ignore rules cover local profile overrides, environment files, credentials, logs, and Maven output. Maven `test` and `package` passed on Java 25; no test sources existed. The user proceeded to P1-T4 after receiving the implementation report.

## P1-T4 — Add the application entry point and initial package structure

**Status:** Completed  
**Purpose and expected outcome:** Create the minimal Spring Boot application entry point and establish the documented package root without generating empty component scaffolding.

**Subtasks:**

1. Add the Spring Boot application class under `com.fkhr.languagemate`.
2. Create only packages needed by the actual Phase 1 implementation.
3. Preserve the proposed package map as guidance for later phases rather than creating empty packages for all components.

**Dependencies:** P1-T1. Can proceed independently of P1-T2 and P1-T3.

**Expected files/components:** Create a `com.fkhr.languagemate` application class under `src/main/java`.

**Acceptance criteria:**

- The application class is discovered by Spring Boot component scanning.
- The package root aligns with the documented structure.
- No placeholder business components or speculative abstractions are added.

**Recommended tests:** Compile and start the application; add a minimal context-load test only if the existing project setup calls for one.

**Complexity:** Small.

**Implementation record:** Added `LanguageMateApplication` under `com.fkhr.languagemate` and aligned the package-map examples in the architecture and implementation-plan documents. `mvn clean package` passed using Java 25. The packaged application started with the default `local` profile; the startup smoke check confirmed zero stdout bytes after disabling the Spring Boot banner. No test sources or placeholder business packages were added. The user proceeded to P1-T5 after receiving the implementation report.

## P1-T5 — Verify the foundation builds and starts

**Status:** Completed  
**Purpose and expected outcome:** Confirm the assembled Phase 1 foundation is usable before proceeding to the database phase.

**Subtasks:**

1. Run the Maven build using Java 25.
2. Start the application with default configuration.
3. Confirm configuration is loaded and startup completes.
4. Review tracked files for accidental secrets or generated artifacts.

**Dependencies:** P1-T1 through P1-T4.

**Expected files/components:** No intended source changes; fix only Phase 1 issues found during verification.

**Acceptance criteria:**

- The project builds successfully.
- The application starts with Java 25.
- Configuration loads correctly.
- No secrets are committed.

**Recommended tests:** Maven build and application startup. Any additional tests should be limited to verifying foundation behavior.

**Complexity:** Small.

**Implementation record:** `mvn clean verify` passed using Java 25. No test sources exist, so Maven had no automated tests to run. The packaged JAR started successfully with the default `local` profile, wrote startup logs to the configured user-home log, and emitted zero stdout bytes. A scan of all nine tracked files found no likely credential values or generated/local files. Added ignore rules for the existing untracked IntelliJ `.idea/` directory and root `language-mate.iml`; no source fixes were needed. The user reviewed and accepted P1-T5.

## Task relationships and participation

P1-T2, P1-T3, and P1-T4 can be developed independently once P1-T1 establishes the project baseline. P1-T5 depends on all four tasks.

The main decision to review is the Spring Boot version and compatible MCP STDIO starter. Phase 1’s AI-related work is dependency and integration setup only; hands-on AI behavior belongs to later phases, especially AI Provider Integration, Document Analysis Workflow, and AI Agent.
