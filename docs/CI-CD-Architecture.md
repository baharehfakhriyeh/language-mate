# LanguageMate – Deployment and CI/CD Architecture

## 1. Purpose

Define the containerization, Kubernetes deployment, and CI/CD architecture for the LanguageMate application.

The objective is to provide a repeatable deployment process that allows LanguageMate to run locally in Docker Desktop Kubernetes and supports automated testing, Docker image building, publishing, and deployment.

This document describes the target architecture and implementation requirements. Existing project architecture and implementation conventions must be inspected before making changes.

## 2. Technology Stack

| Component | Technology |
|---|---|
| Application | Java 25, Spring Boot |
| MCP Transport | Streamable HTTP |
| Containerization | Docker |
| Container Orchestration | Kubernetes |
| Local Kubernetes Cluster | Docker Desktop (Kind) |
| Kubernetes Configuration | Kustomize |
| Database | PostgreSQL with pgvector |
| CI/CD | GitHub Actions |
| Container Registry | GitHub Container Registry (GHCR) |

Do not introduce additional infrastructure or orchestration technologies unless technically necessary.

## 3. Target Architecture

LanguageMate will run as a containerized application inside a local Kubernetes cluster managed by Docker Desktop.

The Kubernetes environment will contain:

- LanguageMate MCP application.
- PostgreSQL database with pgvector.
- Kubernetes Services for internal communication.
- Persistent storage for PostgreSQL data.
- ConfigMaps for non-sensitive application configuration.
- Secrets for sensitive credentials.

The application must expose its existing MCP Streamable HTTP endpoint through a Kubernetes Service.

Initially, LanguageMate will run with a single application replica. Horizontal scaling is outside the initial scope.

PostgreSQL will also run as a single instance with persistent storage.

## 4. Containerization Requirements

### 4.1 Dockerfile

Create a production-ready Dockerfile for the Spring Boot application.

Requirements:

- Use a suitable Java 25 runtime image.
- Follow Docker best practices.
- Use a non-root user where practical.
- Do not include credentials or environment-specific configuration in the image.
- Keep the resulting image reasonably small.
- Support image tagging and versioning.

### 4.2 Application Configuration

Application configuration must be provided through environment variables or mounted configuration files.

Environment-specific configuration must not be hardcoded into the Docker image.

Existing Spring profiles and configuration conventions should be preserved where possible.

### 4.3 Persistent Data

PostgreSQL data must be stored in persistent Kubernetes storage.

Application container restarts or Pod replacements must not result in database data loss.

Google Drive OAuth token data must also be persisted outside the application container's writable filesystem.

## 5. Kubernetes Requirements

Use Kubernetes manifests organized with Kustomize.

The deployment must include:

### 5.1 LanguageMate Application

- Deployment with one replica.
- Kubernetes Service exposing the MCP HTTP endpoint.
- Appropriate CPU and memory resource requests and limits.
- Liveness and readiness probes.
- Configuration injected through ConfigMaps and Secrets.
- Graceful shutdown support.

### 5.2 PostgreSQL

- PostgreSQL image with the required pgvector extension.
- StatefulSet or another suitable Kubernetes workload.
- PersistentVolumeClaim for database storage.
- Kubernetes Service for internal database connectivity.
- Database credentials managed through Kubernetes Secrets.

Database initialization and Flyway migration must follow the application's existing database migration strategy.

### 5.3 Configuration and Secrets

Use ConfigMaps for non-sensitive configuration.

Use Kubernetes Secrets for:

- Database credentials.
- Gemini API key.
- Groq API key.
- Google Drive OAuth credentials and tokens, as appropriate.

Never commit actual credentials or generated secret values to Git.

### 5.4 MCP Connectivity

LanguageMate must remain accessible through MCP Streamable HTTP.

The deployment must provide a stable endpoint for MCP clients.

Use the simplest appropriate local access mechanism, such as port forwarding or a local Kubernetes networking configuration.

Do not introduce an Ingress controller unless required.

Verify MCP session handling before considering multiple application replicas. Session-related requests must be handled according to the existing Spring AI MCP server implementation.

## 6. CI/CD Requirements

Use GitHub Actions for the CI/CD pipeline.

### 6.1 Continuous Integration

On relevant pushes and pull requests:

1. Set up the required Java version.
2. Compile the application.
3. Execute unit tests.
4. Execute integration tests using the project's existing testing strategy.
5. Build the Spring Boot application.
6. Build the Docker image.

The pipeline must fail when compilation or required tests fail.

External credentials must be provided through GitHub Actions Secrets when required by integration tests.

### 6.2 Continuous Delivery

Publish Docker images to GitHub Container Registry (GHCR).

Requirements:

- Authenticate using GitHub Actions permissions.
- Generate versioned image tags.
- Include the Git commit SHA in image identification.
- Support release-based image tags.
- Avoid publishing production deployment images from untrusted pull requests.

### 6.3 Kubernetes Deployment

Provide a repeatable deployment process for the local Docker Desktop Kubernetes cluster.

The deployment process must:

1. Retrieve the intended image version.
2. Apply the Kubernetes configuration.
3. Update the LanguageMate Deployment.
4. Wait for the application to become ready.
5. Verify application health and MCP endpoint availability.

Initially, deployment may be triggered manually. The architecture should allow automated deployment to be introduced without redesigning the CI pipeline.

Do not assume that a GitHub-hosted runner can directly access the developer's local Docker Desktop Kubernetes cluster.

## 7. Security Requirements

- Never commit API keys, OAuth credentials, access tokens, or database passwords.
- Never embed secrets in Docker images.
- Avoid exposing PostgreSQL outside the Kubernetes cluster.
- Use appropriate Kubernetes Secret and volume permissions.
- Ensure Google Drive OAuth token persistence.
- Do not expose management endpoints unnecessarily.
- Use least-privilege permissions for GitHub Actions workflows.

## 8. Out of Scope

The initial implementation does not require:

- Production VPS deployment.
- Cloud Kubernetes services.
- Multi-node production infrastructure.
- High availability for PostgreSQL.
- Horizontal application scaling.
- Service mesh.
- Helm.
- Argo CD or Flux.
- Advanced monitoring platforms.
- Automated production rollback mechanisms.

The architecture should remain extensible without implementing these capabilities now.

## 9. Acceptance Criteria

The implementation is considered complete when:

1. LanguageMate can be built as a Docker image.
2. PostgreSQL with pgvector runs successfully in Kubernetes.
3. LanguageMate runs successfully in Docker Desktop Kubernetes.
4. The MCP Streamable HTTP endpoint is accessible.
5. MCP client connectivity is verified.
6. Database data survives Pod restarts and replacements.
7. Google Drive OAuth token data is persisted appropriately.
8. Sensitive credentials are not included in the Docker image or Git repository.
9. Liveness and readiness probes work correctly.
10. GitHub Actions successfully compiles, tests, and builds the application.
11. Docker images are published to GHCR with appropriate tags.
12. A published image can be deployed to the local Kubernetes cluster.
13. The deployment process and required commands are documented.

## 10. Implementation Guidelines

- Inspect the existing project structure and configuration before implementation.
- Preserve the existing modular monolith architecture.
- Do not introduce unnecessary application modules or services.
- Reuse existing Spring Boot configuration and database migration mechanisms.
- Avoid duplicating application configuration across Docker and Kubernetes.
- Keep Kubernetes manifests maintainable and organized.
- Prefer simple, explicit solutions over introducing additional infrastructure.
- Update the project documentation with the final directory structure, configuration requirements, and deployment commands.

The implementation must be delivered as one cohesive task, covering containerization, Kubernetes deployment, and CI/CD integration.