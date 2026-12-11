package com.fkhr.languagemate.application.pending;

import com.fkhr.languagemate.application.workflow.documentanalysis.PreparedDocumentAnalysis;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Stores prepared analyses in memory until approval or rejection. */
@Service
public class PendingAnalysisService {

    private final ConcurrentMap<String, PendingAnalysis> pendingAnalyses = new ConcurrentHashMap<>();

    public PendingAnalysis register(
            DriveFileMetadata document,
            DocumentScopeRequest scope,
            PreparedDocumentAnalysis preparedAnalysis) {
        Objects.requireNonNull(document, "Document metadata must not be null");
        Objects.requireNonNull(scope, "Document scope must not be null");
        Objects.requireNonNull(preparedAnalysis, "Prepared analysis must not be null");

        PendingAnalysis pendingAnalysis;
        do {
            String id = "pending-" + UUID.randomUUID();
            pendingAnalysis = new PendingAnalysis(
                    id, document, scope, preparedAnalysis, PendingAnalysis.State.PENDING_APPROVAL);
        } while (pendingAnalyses.putIfAbsent(pendingAnalysis.id(), pendingAnalysis) != null);
        return pendingAnalysis;
    }

    public PendingAnalysis register(PreparedDocumentAnalysis preparedAnalysis) {
        Objects.requireNonNull(preparedAnalysis, "Prepared analysis must not be null");
        PendingAnalysis pendingAnalysis;
        do {
            String id = "pending-" + UUID.randomUUID();
            pendingAnalysis = new PendingAnalysis(
                    id, null, null, preparedAnalysis, PendingAnalysis.State.PENDING_APPROVAL);
        } while (pendingAnalyses.putIfAbsent(pendingAnalysis.id(), pendingAnalysis) != null);
        return pendingAnalysis;
    }

    public Optional<PendingAnalysis> find(String id) {
        return Optional.ofNullable(pendingAnalyses.get(requireId(id)));
    }

    public PendingAnalysis claimForApproval(String id) {
        return claim(id, PendingAnalysis.State.APPROVING);
    }

    public PendingAnalysis claimForRejection(String id) {
        return claim(id, PendingAnalysis.State.REJECTING);
    }

    /** Removes an item after its approved data has committed successfully. */
    public void completeApproval(String id) {
        removeClaimed(id, PendingAnalysis.State.APPROVING);
    }

    /** Removes an item after rejection has completed without persistence. */
    public void completeRejection(String id) {
        removeClaimed(id, PendingAnalysis.State.REJECTING);
    }

    /** Makes a claimed approval available again after its persistence transaction fails. */
    public PendingAnalysis restoreAfterFailedApproval(String id) {
        return transition(id, PendingAnalysis.State.APPROVING, PendingAnalysis.State.PENDING_APPROVAL);
    }

    private PendingAnalysis claim(String id, PendingAnalysis.State claimedState) {
        String key = requireId(id);
        return pendingAnalyses.compute(key, (ignored, current) -> {
            requirePresent(key, current);
            if (current.state() != PendingAnalysis.State.PENDING_APPROVAL) {
                throw new IllegalStateException("Pending analysis is already being processed: " + key);
            }
            return current.withState(claimedState);
        });
    }

    private PendingAnalysis transition(String id, PendingAnalysis.State expected, PendingAnalysis.State next) {
        String key = requireId(id);
        return pendingAnalyses.compute(key, (ignored, current) -> {
            requirePresent(key, current);
            requireState(key, current, expected);
            return current.withState(next);
        });
    }

    private void removeClaimed(String id, PendingAnalysis.State expected) {
        String key = requireId(id);
        pendingAnalyses.compute(key, (ignored, current) -> {
            requirePresent(key, current);
            requireState(key, current, expected);
            return null;
        });
    }

    private void requirePresent(String id, PendingAnalysis current) {
        if (current == null) {
            throw new IllegalArgumentException("Pending analysis not found: " + id);
        }
    }

    private void requireState(String id, PendingAnalysis current, PendingAnalysis.State expected) {
        if (current.state() != expected) {
            throw new IllegalStateException("Pending analysis %s is %s, expected %s"
                    .formatted(id, current.state(), expected));
        }
    }

    private String requireId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Pending analysis ID must not be blank");
        }
        return id;
    }
}
