package com.fkhr.languagemate.application.pending;

import com.fkhr.languagemate.application.workflow.documentanalysis.PreparedDocumentAnalysis;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PendingAnalysisServiceTest {

    private final PendingAnalysisService service = new PendingAnalysisService();

    @Test
    void givenAnalysis_whenRegisterAndFind_thenReturnsPendingItemWithMetadataAndScope() {
        DriveFileMetadata document = document();
        DocumentScopeRequest scope = DocumentScopeRequest.pageRange(2, 4);

        PendingAnalysis registered = service.register(document, scope, preparedAnalysis());

        assertTrue(registered.id().startsWith("pending-"));
        assertEquals(PendingAnalysis.State.PENDING_APPROVAL, registered.state());
        assertEquals(document, service.find(registered.id()).orElseThrow().document());
        assertEquals(scope, service.find(registered.id()).orElseThrow().scope());
        assertEquals(preparedAnalysis(), service.find(registered.id()).orElseThrow().preparedAnalysis());
    }

    @Test
    void givenUnknownId_whenFinding_thenReturnsEmptyAndClaimFails() {
        assertTrue(service.find("missing").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> service.claimForApproval("missing"));
    }

    @Test
    void givenPendingAnalysis_whenApprovalCompletes_thenRemovesItem() {
        PendingAnalysis registered = register();

        PendingAnalysis claimed = service.claimForApproval(registered.id());
        assertEquals(PendingAnalysis.State.APPROVING, claimed.state());
        service.completeApproval(registered.id());

        assertTrue(service.find(registered.id()).isEmpty());
    }

    @Test
    void givenPendingAnalysis_whenRejectionCompletes_thenRemovesItemWithoutPersistence() {
        PendingAnalysis registered = register();

        PendingAnalysis claimed = service.claimForRejection(registered.id());
        assertEquals(PendingAnalysis.State.REJECTING, claimed.state());
        service.completeRejection(registered.id());

        assertTrue(service.find(registered.id()).isEmpty());
    }

    @Test
    void givenFailedApproval_whenRestoring_thenCanBeClaimedAgain() {
        PendingAnalysis registered = register();
        service.claimForApproval(registered.id());

        PendingAnalysis restored = service.restoreAfterFailedApproval(registered.id());
        PendingAnalysis retried = service.claimForApproval(registered.id());

        assertEquals(PendingAnalysis.State.PENDING_APPROVAL, restored.state());
        assertEquals(PendingAnalysis.State.APPROVING, retried.state());
    }

    @Test
    void givenApprovalAndRejectionRace_whenBothClaim_thenOnlyOneCanClaimAnalysis() throws Exception {
        PendingAnalysis registered = register();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Boolean> approval = executor.submit(() -> {
                start.await();
                try {
                    service.claimForApproval(registered.id());
                    return true;
                } catch (IllegalStateException | IllegalArgumentException exception) {
                    return false;
                }
            });
            Future<Boolean> rejection = executor.submit(() -> {
                start.await();
                try {
                    service.claimForRejection(registered.id());
                    return true;
                } catch (IllegalStateException | IllegalArgumentException exception) {
                    return false;
                }
            });

            start.countDown();
            assertFalse(approval.get() && rejection.get());
            assertTrue(approval.get() || rejection.get());
        }
    }

    private PendingAnalysis register() {
        return service.register(document(), DocumentScopeRequest.wholeDocument(), preparedAnalysis());
    }

    private DriveFileMetadata document() {
        return new DriveFileMetadata("drive-1", "German.txt", "text/plain", null, 100L);
    }

    private PreparedDocumentAnalysis preparedAnalysis() {
        return new PreparedDocumentAnalysis(1, List.of(), List.of(), List.of());
    }
}
