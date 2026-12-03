# Phase 8 — Document Processing

## Phase objective

Convert supported Google Drive documents into normalized, scoped text chunks with page and lesson metadata, ready for later analysis and retrieval. Processing remains in memory: it does not generate AI analysis, request approval, or persist data.

## Phase findings and boundaries

- Phase 7 provides `DocumentSource` for document streams and `GoogleDriveDocumentSource` as its Google Drive implementation.
- Phase 2 provides document and chunk models, persistence mappings, and chunk metadata fields. Processing produces in-memory content without writing to repositories.
- No PDF, DOCX, or TXT extraction, scope selection, normalization, or chunking implementation exists yet.
- Document Processing depends on `DocumentSource`, not Google Drive classes, persistence, or AI integration.
- Phase 9 and later own AI analysis, embedding generation, approval, persistence, semantic retrieval, and user clarification. Phase 8 reports when a requested scope cannot be established.
- Chunk size and overlap, normalization details, and lesson-heading patterns are not prescribed by the design documents. These should be made explicit during implementation review and tested against representative documents.

## Task sequencing

P8-T1 precedes P8-T2, which precedes P8-T3. Scope selection requires extracted text and location metadata; chunking requires scoped content and metadata. The tasks remain within the existing Document Processing component.

## P8-T1 — Extract and normalize supported document content

**Status:** Completed.

**Purpose and expected outcome:** Extract readable text from text-based PDF, DOCX, and TXT streams, preserving page boundaries when the format provides them. Return a consistent in-memory representation for later scoping.

**Subtasks:**

1. Define the extracted-content representation needed to carry text and available page information.
2. Implement extraction for PDF, DOCX, and TXT through `DocumentSource`.
3. Normalize extracted text for downstream processing while preserving meaningful paragraphs and page associations.
4. Return clear errors for unsupported formats, unreadable documents, and PDFs with no extractable text.

**Dependencies:** Phase 7 `DocumentSource` and existing project/document infrastructure from earlier phases. No dependency on other Phase 8 tasks.

**Expected files/components:** New classes under `document.processing`; Maven dependency changes only if existing dependencies do not provide suitable extractors; focused tests and representative fixtures.

**Acceptance criteria:**

- PDF, DOCX, and TXT content can be extracted through `DocumentSource`.
- PDF page information is preserved where available; TXT and DOCX do not claim unreliable page metadata.
- Normalization preserves meaningful text structure needed by later processing.
- Unsupported, unreadable, empty, or non-extractable content fails with an actionable processing error.
- Processing introduces no AI calls, database writes, or Google Drive-specific dependency.

**Recommended tests:** Representative format fixtures; PDF page extraction and empty/scanned PDF behavior; whitespace and paragraph normalization; unsupported or malformed input errors.

**Estimated complexity:** Medium.

## P8-T2 — Select whole-document, lesson, and page-range scopes

**Status:** Completed.

**Purpose and expected outcome:** Select requested content from extracted text, identify numeric lesson associations where reliable, and signal when the requested scope cannot be established without broadening it.

**Subtasks:**

1. Represent whole-document, lesson-number, and page-range requests and processing outcomes.
2. Select page ranges using available page metadata.
3. Identify lesson boundaries and numeric lesson numbers with testable patterns; leave metadata unknown when identification is unreliable.
4. Return an explicit unavailable-scope outcome when requested pages or lessons cannot be established, without silently selecting the whole document.

**Dependencies:** P8-T1.

**Expected files/components:** Scope request/result types and scope-selection logic under `document.processing`; focused tests and fixtures.

**Acceptance criteria:**

- Whole-document, selected-lesson, and page-range requests are represented distinctly.
- Results contain only content attributable to the requested scope.
- Lesson numbers are numeric; unknown or ambiguous associations remain unknown.
- Missing page information or unrecognized lesson boundaries produce a scope-unavailable outcome.
- An unavailable page or lesson request is never silently broadened to whole-document content.
- The calling workflow receives enough information to ask the user what to do.

**Recommended tests:** Whole-document selection; valid and invalid page ranges; lesson matching; ambiguous or unknown lessons; unavailable requested scopes.

**Estimated complexity:** Medium.

**Future improvement note:** The current implementation recognizes a fixed set of lesson-heading labels. In a future enhancement, derive the labels from the user prompt and pass them into scope selection so multilingual heading labels can be supported. Keep lesson metadata numeric and AI orchestration outside Document Processing.

## P8-T3 — Chunk scoped content with page and lesson metadata

**Status:** Completed.

**Purpose and expected outcome:** Divide scoped content into ordered, usable chunks and associate each chunk with available page and lesson metadata, matching the existing document chunk model.

**Subtasks:**

1. Establish and document practical chunk-size and overlap behavior that preserves paragraph and page boundaries where possible.
2. Chunk selected content without losing source order.
3. Assign chunk index, page number, and numeric lesson metadata where reliably available.
4. Handle content that is empty after extraction or scope selection with a clear processing outcome.

**Dependencies:** P8-T1 and P8-T2.

**Expected files/components:** Chunking logic under `document.processing`; reuse existing chunk metadata conventions; focused tests and fixtures. No persistence.

**Acceptance criteria:**

- Chunks retain source order and use consistently documented indices.
- Chunk size and overlap are explicit and exercised by tests.
- Page and lesson metadata are populated only when supported by extracted and scoped content.
- Unknown lesson associations remain unknown.
- Chunking performs no embedding generation or persistence.

**Recommended tests:** Ordering; size/overlap behavior; page and lesson metadata propagation; boundary handling; empty scoped content.

**Estimated complexity:** Medium.

## Sequencing and participation

P8-T1 → P8-T2 → P8-T3. P8-T1 and P8-T2 are suitable for pair programming because they involve format-library choices and deciding when metadata is reliable. No AI implementation is planned in this phase.

## Future-phase work excluded

- AI vocabulary or grammar analysis and workflow prompts.
- Embedding generation.
- Pending analysis, user approval, and database persistence.
- Semantic search and RAG.
- OCR or scanned-PDF support.
- Changes to Google Drive authentication or search behavior.

## Phase completion notes

- WBS approved by the user on 2026-12-03.
- All three tasks were implemented, reviewed, and approved by the user on 2026-12-03; their statuses are recorded together here at phase end, following `AGENTS.md`.
- P8-T1 added PDF, DOCX, and UTF-8 TXT extraction and normalization, including PDF page text; its focused tests passed.
- P8-T2 added whole-document, page-range, and lesson scope selection. Recognized lesson labels map to numeric-only lesson metadata. A future improvement is recorded to pass labels derived from the user's prompt into scope selection for multilingual headings.
- P8-T3 added page/lesson-aware chunking with zero-based document-wide indices, paragraph/sentence/word boundary handling, a 2,500-character target, and up to 250 characters of overlap within a segment.
- Final default Maven package build passed: 116 tests run, 0 failures, 0 errors, 7 skipped. Focused Phase 8 tests passed.
- Phase 8 is complete. The next roadmap phase is Phase 9 — Document Analysis Workflow; implementation awaits the user's assignment.
