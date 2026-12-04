package com.fkhr.languagemate.application.pending;

import com.fkhr.languagemate.application.workflow.documentanalysis.PreparedDocumentAnalysis;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;

import java.util.Objects;

/** Immutable data and lifecycle state for an analysis awaiting user approval. */
public record PendingAnalysis(
        String id,
        DriveFileMetadata document,
        DocumentScopeRequest scope,
        PreparedDocumentAnalysis preparedAnalysis,
        State state) {

    public PendingAnalysis {
        Objects.requireNonNull(id, "Pending analysis ID must not be null");
        Objects.requireNonNull(document, "Document metadata must not be null");
        Objects.requireNonNull(scope, "Document scope must not be null");
        Objects.requireNonNull(preparedAnalysis, "Prepared analysis must not be null");
        Objects.requireNonNull(state, "Pending analysis state must not be null");
    }

    PendingAnalysis withState(State newState) {
        return new PendingAnalysis(id, document, scope, preparedAnalysis, newState);
    }

    public enum State {
        PENDING_APPROVAL,
        APPROVING,
        REJECTING
    }
}
