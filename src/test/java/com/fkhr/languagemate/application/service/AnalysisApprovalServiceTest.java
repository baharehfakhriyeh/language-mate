package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.application.pending.PendingAnalysis;
import com.fkhr.languagemate.application.pending.PendingAnalysisService;
import com.fkhr.languagemate.application.workflow.documentanalysis.PreparedDocumentAnalysis;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AnalysisApprovalServiceTest {

    @Test
    void givenPersistenceCommits_whenApproving_thenRemovesPendingItemAndReturnsSummary() {
        PendingAnalysisService pendingService = new PendingAnalysisService();
        PendingAnalysis pending = pendingService.register(
                document(), DocumentScopeRequest.wholeDocument(), preparedAnalysis());
        ApprovedAnalysisPersistence persistence = mock(ApprovedAnalysisPersistence.class);
        AnalysisApprovalResult expected = new AnalysisApprovalResult(31L, 2, 3, 1);
        when(persistence.persist(any(PendingAnalysis.class))).thenReturn(expected);
        AnalysisApprovalService service = new AnalysisApprovalService(pendingService, persistence);

        AnalysisApprovalResult result = service.approve(pending.id());

        assertEquals(expected, result);
        assertTrue(pendingService.find(pending.id()).isEmpty());
        verify(persistence).persist(org.mockito.ArgumentMatchers.argThat(
                item -> item.state() == PendingAnalysis.State.APPROVING));
    }

    @Test
    void givenPersistenceFails_whenApproving_thenRestoresPendingItemForRetry() {
        PendingAnalysisService pendingService = new PendingAnalysisService();
        PendingAnalysis pending = pendingService.register(
                document(), DocumentScopeRequest.wholeDocument(), preparedAnalysis());
        ApprovedAnalysisPersistence persistence = mock(ApprovedAnalysisPersistence.class);
        when(persistence.persist(any(PendingAnalysis.class))).thenThrow(new IllegalStateException("persistence failed"));
        AnalysisApprovalService service = new AnalysisApprovalService(pendingService, persistence);

        assertThrows(IllegalStateException.class, () -> service.approve(pending.id()));

        assertEquals(PendingAnalysis.State.PENDING_APPROVAL,
                pendingService.find(pending.id()).orElseThrow().state());
    }

    @Test
    void givenPendingAnalysis_whenRejecting_thenRemovesItWithoutPersisting() {
        PendingAnalysisService pendingService = new PendingAnalysisService();
        PendingAnalysis pending = pendingService.register(
                document(), DocumentScopeRequest.wholeDocument(), preparedAnalysis());
        ApprovedAnalysisPersistence persistence = mock(ApprovedAnalysisPersistence.class);
        AnalysisApprovalService service = new AnalysisApprovalService(pendingService, persistence);

        service.reject(pending.id());

        assertTrue(pendingService.find(pending.id()).isEmpty());
        org.mockito.Mockito.verifyNoInteractions(persistence);
    }

    private DriveFileMetadata document() {
        return new DriveFileMetadata("drive-1", "German.txt", "text/plain", null, 100L);
    }

    private PreparedDocumentAnalysis preparedAnalysis() {
        return new PreparedDocumentAnalysis(1, List.of(), List.of(), List.of());
    }
}
