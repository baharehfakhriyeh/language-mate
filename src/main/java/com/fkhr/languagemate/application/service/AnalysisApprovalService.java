package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.application.pending.PendingAnalysis;
import com.fkhr.languagemate.application.pending.PendingAnalysisService;
import org.springframework.stereotype.Service;

import java.util.Objects;

/** Coordinates pending state around the transactional approved-analysis save. */
@Service
public class AnalysisApprovalService {

    private final PendingAnalysisService pendingAnalysisService;
    private final ApprovedAnalysisPersistence approvedAnalysisPersistence;

    public AnalysisApprovalService(
            PendingAnalysisService pendingAnalysisService,
            ApprovedAnalysisPersistence approvedAnalysisPersistence) {
        this.pendingAnalysisService = Objects.requireNonNull(pendingAnalysisService);
        this.approvedAnalysisPersistence = Objects.requireNonNull(approvedAnalysisPersistence);
    }

    public AnalysisApprovalResult approve(String pendingAnalysisId) {
        PendingAnalysis pendingAnalysis = pendingAnalysisService.claimForApproval(pendingAnalysisId);
        try {
            AnalysisApprovalResult result = approvedAnalysisPersistence.persist(pendingAnalysis);
            pendingAnalysisService.completeApproval(pendingAnalysisId);
            return result;
        } catch (RuntimeException persistenceFailure) {
            try {
                pendingAnalysisService.restoreAfterFailedApproval(pendingAnalysisId);
            } catch (RuntimeException restoreFailure) {
                persistenceFailure.addSuppressed(restoreFailure);
            }
            throw persistenceFailure;
        }
    }

    public void reject(String pendingAnalysisId) {
        pendingAnalysisService.claimForRejection(pendingAnalysisId);
        pendingAnalysisService.completeRejection(pendingAnalysisId);
    }
}
