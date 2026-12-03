# Phase 7 — Google Drive Integration

## Phase objective

Implement authenticated, read-only access to Google Drive for file search, metadata retrieval, and document download through a `DocumentSource` contract.

## Phase findings and boundaries

- Phase 2 already provides the `Document` model and PostgreSQL persistence for Drive file ID, name, MIME type, web link, and size. The MCP design defines metadata search and requires it to avoid downloads and database writes.
- No Google Drive client, OAuth implementation, token storage, or `DocumentSource` interface exists yet, and no Google Drive dependency is present in `pom.xml`.
- Google Drive Integration implements `DocumentSource`; Document Processing must depend only on that interface.
- The supported downloaded formats are PDF, DOCX, and TXT. Extraction, normalization, scope selection, chunking, and document analysis belong to later phases.
- OAuth client type and the initial-consent return flow are not specified in the design documents. Resolve these during P7-T1's pre-implementation review.

## P7-T1 — Authenticate with Google Drive and store OAuth tokens locally

**Status:** Completed

**Purpose and expected outcome:** Enable the local application to authorize with Google Drive, retain OAuth tokens outside the repository, refresh access tokens when possible, and report revoked or invalid credentials clearly.

**Subtasks:**

1. Configure the Google Cloud project and enable the Drive API.
2. Select and configure the OAuth client and the least-privilege read-only scope that supports the planned metadata and content operations.
3. Implement token storage under an application-specific directory outside the repository, following the architecture's `~/.languagemate/credentials/google-drive-token.json` example.
4. Handle token refresh, revoked authorization, and missing or invalid credentials without exposing sensitive details.
5. Add focused tests for token storage and refresh/error handling; verify the initial authorization flow with the configured Google account.

**Dependencies:** Project foundation and configuration from Phase 1. This task must precede P7-T2 and P7-T3.

**Expected files/components:** Google Drive configuration and OAuth code under `integration/googledrive`; likely configuration changes in `pom.xml` and `application.yml`; placeholder configuration only if required. OAuth client credentials and tokens remain outside source control.

**Acceptance criteria:**

- The application can authorize against Google Drive using read-only access.
- Tokens are stored outside the repository and are not stored in PostgreSQL.
- Access tokens refresh where supported; revoked or unusable authorization produces a clear, safe error.
- Credentials are not logged or returned in application responses.

**Recommended tests:** Unit tests for token storage and error handling, with temporary files where appropriate. A credentialed authorization check using the user's Google account is needed to verify the real OAuth setup.

**Estimated complexity:** Large.

**Participation:** The user configures or provides the Google Cloud OAuth client details and completes initial account consent. Credentials belong in local configuration or the designated external credentials directory, not in chat or committed files.

## P7-T2 — Search Drive files and retrieve metadata

**Status:** Completed

**Purpose and expected outcome:** Find files from a search query and return the metadata defined by the MCP contract, without downloading content or creating/updating database records.

**Subtasks:**

1. Implement Drive file search using the authenticated client and the query contract in `docs/MCP_DESIGN.md`.
2. Map Drive results to the existing document metadata fields: file ID, name, MIME type, web view link, and file size.
3. Handle empty results and Drive API failures with understandable errors.
4. Verify that metadata retrieval does not download content or invoke document persistence.

**Dependencies:** P7-T1. Independent of P7-T3 once authentication is available.

**Expected files/components:** Search and metadata operations under `integration/googledrive`; tests for mapping, empty results, API errors, and metadata-only behavior. Reuse the existing `Document` model where appropriate; do not persist search results.

**Acceptance criteria:**

- A query returns matching Drive files with the available contract fields.
- Empty matches are handled predictably.
- Metadata-only retrieval performs no content download and creates or updates no database records.

**Recommended tests:** Unit tests with a mocked Drive API client, including a check that metadata lookup does not invoke download. Verify the operation against the user's Drive during external integration testing.

**Estimated complexity:** Medium.

## P7-T3 — Download document content through `DocumentSource`

**Status:** Completed

**Purpose and expected outcome:** Let later document-processing work retrieve file content through an abstraction, with Google Drive as its implementation.

**Subtasks:**

1. Define the minimal `DocumentSource` contract needed by Phase 8 and place it with document processing, preserving the dependency rule that processing does not depend directly on Google Drive.
2. Implement the contract in Google Drive Integration.
3. Download supported PDF, DOCX, and TXT files as content for the caller; leave extraction, normalization, scope selection, and chunking to Phase 8.
4. Handle missing files, unsupported file types, and Drive download failures.
5. Test content retrieval and error handling, then verify a supported file download against Drive.

**Dependencies:** P7-T1. Can proceed independently of P7-T2 after authentication is available.

**Expected files/components:** A minimal `DocumentSource` interface under `document/processing`, its Google Drive implementation under `integration/googledrive`, and focused tests. Reuse Drive metadata where useful.

**Acceptance criteria:**

- Document Processing can request content through `DocumentSource` without depending on Google Drive classes.
- Google Drive Integration downloads supported PDF, DOCX, and TXT content.
- Download errors are clear and do not expose credentials.
- The original file remains in Drive; this task does not extract text or persist document data.

**Recommended tests:** Unit tests for supported content, unsupported types, missing files, and API failures. A real Drive download check requires the configured account and a representative supported file.

**Estimated complexity:** Medium.

## Phase sequencing and participation

P7-T1 is first. P7-T2 and P7-T3 can proceed independently after authentication is available. The main dependencies are Phase 1 configuration and the existing document model/persistence from Phase 2. Phase 8 will consume `DocumentSource`.

## Future work and exclusions

- Document extraction, page or lesson scoping, chunking, and document analysis belong to later phases.
- Google Workspace-native file export is not included; the supported formats for this phase are PDF, DOCX, and TXT.
- Do not persist metadata search results or original document content.

## Phase completion notes

- WBS approved by the user on 2026-11-29.
- Task outcomes and statuses are to be recorded together at phase end, following `AGENTS.md`.
- Phase 7 tasks were reviewed by the user and marked completed on 2026-12-02. The implementation review found these follow-up improvements for future work:
  - Distinguish unsupported Drive file types from missing files when opening a document through `DocumentSource`.
  - Add focused OAuth tests for token persistence, refresh, revoked authorization, and missing or invalid credentials.
  - Explicitly protect and verify local OAuth token-file permissions.
