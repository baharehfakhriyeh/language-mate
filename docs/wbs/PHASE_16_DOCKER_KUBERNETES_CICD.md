# Phase 16 — Docker, Kubernetes and CI/CD

## Objective

Package LanguageMate as a Java 25 container, deploy it with PostgreSQL and pgvector to Docker Desktop Kubernetes using Kustomize, and add GitHub Actions CI and GHCR publishing. Provide a documented local deployment workflow without assuming GitHub-hosted runners can reach the developer's cluster.

## Dependency shape

```text
16.1 Containerize and configure the application
          ├───────────────┐
          ▼               ▼
16.2 Local Kubernetes   16.3 CI and image publishing
          └───────┬───────┘
                  ▼
16.4 Document and verify local delivery
```

Tasks 16.2 and 16.3 depend on 16.1 and can proceed independently. Task 16.4 depends on both.

## Dependencies on previous phases

- Phase 1: Java 25 Spring Boot application, Maven build, and configuration conventions.
- Phase 2: PostgreSQL, pgvector, Flyway migrations, and persistence behavior.
- Phase 7: Google Drive OAuth credentials and token storage.
- Phase 12: MCP Streamable HTTP endpoint and local request protections.
- Phase 14: unit and PostgreSQL integration testing strategy and quality baseline.

## Tasks

### Task 16.1 — Containerize and configure the application

**Purpose and expected outcome:** Build a production-ready Java 25 container image and ensure runtime configuration and secrets remain external to the image.

**Subtasks:**

1. Inspect and preserve the existing Maven packaging, Java 25, Spring Boot, profile, and environment-variable conventions.
2. Add a Dockerfile using a suitable Java 25 runtime, following Docker best practices and using a non-root user where practical.
3. Ensure credentials and environment-specific configuration are excluded from the image and support runtime configuration through environment variables or mounted files.
4. Verify image construction, application startup, and configuration injection using non-production/test values.

**Dependencies:** None within Phase 16; depends on the application foundation and runtime configuration established in Phases 1–2 and 7.

**Expected files/components:** Dockerfile and, only if needed by the chosen image build approach, minimal Docker-specific build support and ignore configuration; existing Maven packaging and application configuration conventions.

**Acceptance criteria:**

- The Java 25 Spring Boot application builds into a runnable Docker image.
- The image does not contain API keys, OAuth credentials/tokens, or environment-specific local configuration.
- Runtime configuration can be provided externally without changing the image.
- The image runs the application using a non-root user where practical.
- Image build and startup are verified.

**Recommended verification:** Build the image; inspect its runtime user and included files; start it with test configuration and verify application startup. Do not include live credentials in verification output.

**Complexity:** Medium

**Status:** Not Started

### Task 16.2 — Deploy the application and database locally

**Purpose and expected outcome:** Run LanguageMate and PostgreSQL with pgvector in Docker Desktop Kubernetes using Kustomize, with persistent data and a locally accessible MCP endpoint.

**Subtasks:**

1. Add Kustomize manifests for the application Deployment and Service, PostgreSQL workload and internal Service, persistent database storage, ConfigMaps, and Secret references.
2. Configure one application replica, resource requests and limits, liveness and readiness probes, and graceful shutdown.
3. Persist Google Drive OAuth token data outside the application container's writable filesystem and protect mounted secrets and volumes appropriately.
4. Provide a stable local MCP access method, such as port forwarding, and verify MCP session behavior with the existing Spring AI server.
5. Verify Flyway initialization, MCP connectivity, and database data survival across PostgreSQL Pod replacement.

**Dependencies:** Task 16.1; Phases 2, 7, and 12.

**Expected files/components:** Kustomize base/manifests, local-only ignored secret inputs or examples, and focused deployment configuration; application configuration changes only where required for Kubernetes networking, probes, or graceful shutdown.

**Acceptance criteria:**

- PostgreSQL with pgvector runs inside the local Kubernetes cluster with persistent storage and no externally exposed database Service.
- LanguageMate starts with one replica, runs Flyway, and becomes ready under the configured probes.
- MCP Streamable HTTP is reachable and verified from an MCP client through the chosen local access method.
- Database data and Google Drive OAuth token data survive application Pod replacement; database data survives database Pod replacement.
- No actual credentials or generated secret values are committed.

**Recommended verification:** Apply Kustomize configuration to Docker Desktop Kubernetes; inspect Pod, Service, PVC, and readiness state; exercise MCP connectivity; restart/replace Pods and verify persistence. Confirm probe and security endpoint exposure is limited to intended use.

**Complexity:** Large

**Status:** Not Started

### Task 16.3 — Add CI and image publishing

**Purpose and expected outcome:** Use GitHub Actions to compile, test, package, build the container image, and publish trusted image versions to GHCR.

**Subtasks:**

1. Configure workflows to set up Java 25, compile, run unit tests, package the Spring Boot application, and build the Docker image on relevant pushes and pull requests.
2. Integrate the existing PostgreSQL integration-test strategy with an isolated CI PostgreSQL/pgvector service and credentials where required; do not use application data.
3. Publish to GHCR using least-privilege workflow permissions, commit-SHA identification, version/release tags, and trusted-event restrictions that prevent publication from untrusted pull requests.
4. Verify workflow success/failure behavior and image tags for the supported event types.

**Dependencies:** Task 16.1; Phase 14 testing strategy. May proceed independently of Task 16.2 after Task 16.1.

**Expected files/components:** GitHub Actions workflow files and any minimal build/test configuration needed to use the existing Maven test profiles.

**Acceptance criteria:**

- GitHub Actions compiles and tests the application, packages it, and builds the Docker image.
- Required tests run against an isolated PostgreSQL/pgvector test service where configured; a failed compilation or required test fails the workflow.
- Trusted workflows publish GHCR images with commit SHA and appropriate release/version tags.
- Untrusted pull requests cannot publish images; credentials and permissions are least-privilege.

**Recommended verification:** Validate workflow syntax and event/permission configuration; execute CI where available; confirm failing tests prevent publication and trusted pushes/releases produce the intended tags.

**Complexity:** Medium

**Status:** Not Started

### Task 16.4 — Document and verify the complete local delivery path

**Purpose and expected outcome:** Make setup and deployment repeatable, and verify that a GHCR image can be deployed and used from local Docker Desktop Kubernetes.

**Subtasks:**

1. Document prerequisites, local secrets setup, image selection, Kustomize commands, local MCP access, readiness checks, and troubleshooting-relevant verification steps.
2. Reconcile the README and deployment documentation with the Phase 16 local Kubernetes target, including the previous statement that Docker/Kubernetes are not required for the MVP.
3. Deploy a published image to Docker Desktop Kubernetes and verify application health, MCP connectivity, database persistence, and OAuth token persistence.

**Dependencies:** Tasks 16.2 and 16.3; may require user-provided local cluster readiness, repository GHCR settings, and local credential setup.

**Expected files/components:** README and deployment documentation; verified Kustomize deployment and CI/CD workflows.

**Acceptance criteria:**

- A developer can follow the documented steps to configure secrets, deploy a selected GHCR image locally, wait for readiness, and connect an MCP client.
- The documented commands and configuration match the verified implementation.
- The full deployment acceptance criteria in `docs/CI-CD-Architecture.md` are verified.

**Recommended verification:** Follow the documented procedure from a clean local deployment state; verify application/MCP operation and persistence across Pod replacement.

**Complexity:** Medium

**Status:** Not Started

## Participation and learning

- The user supplies or configures local Docker Desktop Kubernetes access, actual local runtime secrets/OAuth files, and GitHub repository secrets/settings as needed. Secret values remain outside the repository.
- The user participates in MCP client connectivity verification in the configured desktop environment when needed.

## Out of scope

- Production VPS or cloud Kubernetes deployment.
- Direct deployment from a GitHub-hosted runner to the developer's local cluster.
- Helm, Argo CD/Flux, service mesh, ingress controller unless required, multi-node infrastructure, high availability, horizontal scaling, advanced monitoring, or automated production rollback.

## Technical risks and decisions

- The application currently binds to `127.0.0.1:9091`; a Pod must listen on its network interface. The container configuration and local Service/port-forward access must continue to meet the existing loopback Host and Origin checks.
- The current dependency set does not expose Spring Boot health endpoints. Probe implementation may require adding Actuator or using an alternative; endpoint exposure must remain limited.
- The existing PostgreSQL integration profile expects a dedicated disposable database and performs schema cleanup. CI needs an isolated PostgreSQL/pgvector service.
- Google Drive credential and token paths default beneath `${user.home}`. Container mounts and permissions must persist token data without including secrets in the image or repository.
- The previous MVP deployment description says Docker/Kubernetes are not required. Phase 16 defines local Kubernetes deployment as the new target; affected documentation must be reconciled.

## Phase completion notes

Update task statuses and record implementation/verification results together at phase close, after user review and acceptance, in accordance with `AGENTS.md`.
