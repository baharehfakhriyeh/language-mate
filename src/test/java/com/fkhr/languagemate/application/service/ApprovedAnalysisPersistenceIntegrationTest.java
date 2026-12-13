package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.LanguageMateApplication;
import com.fkhr.languagemate.application.pending.PendingAnalysis;
import com.fkhr.languagemate.application.pending.PendingAnalysisService;
import com.fkhr.languagemate.application.workflow.documentanalysis.PreparedDocumentAnalysis;
import com.fkhr.languagemate.document.management.model.Document;
import com.fkhr.languagemate.document.management.model.DocumentAnalysis;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.document.management.repository.DocumentAnalysisRepository;
import com.fkhr.languagemate.document.management.repository.DocumentChunkRepository;
import com.fkhr.languagemate.document.management.repository.DocumentRepository;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import com.fkhr.languagemate.document.processing.PreparedDocumentChunk;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.knowledge.repository.GrammarEmbeddingRepository;
import com.fkhr.languagemate.knowledge.repository.GrammarRepository;
import com.fkhr.languagemate.knowledge.repository.VocabularyEmbeddingRepository;
import com.fkhr.languagemate.knowledge.repository.VocabularyRepository;
import com.fkhr.languagemate.knowledge.repository.WordTypeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = LanguageMateApplication.class)
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "languagemate.postgres.integration", matches = "true")
class ApprovedAnalysisPersistenceIntegrationTest {

    @Autowired
    private AnalysisApprovalService approvalService;

    @Autowired
    private PendingAnalysisService pendingAnalysisService;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private DocumentAnalysisRepository analysisRepository;

    @Autowired
    private DocumentChunkRepository chunkRepository;

    @Autowired
    private VocabularyRepository vocabularyRepository;

    @Autowired
    private VocabularyEmbeddingRepository vocabularyEmbeddingRepository;

    @Autowired
    private GrammarRepository grammarRepository;

    @Autowired
    private GrammarEmbeddingRepository grammarEmbeddingRepository;

    @Autowired
    private WordTypeRepository wordTypeRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void givenNewApprovedAnalysis_whenPersisting_thenSavesDocumentAnalysisChunksKnowledgeAndEmbeddings() {
        String suffix = UUID.randomUUID().toString();
        String driveFileId = "approval-success-" + suffix;
        PendingAnalysis pending = register(driveFileId, "word-" + suffix, "rule-" + suffix);
        PendingAnalysis additionalAnalysis = register(
                driveFileId, "other-word-" + suffix, "other-rule-" + suffix);

        try {
            AnalysisApprovalResult result = approvalService.approve(pending.id());
            AnalysisApprovalResult additionalResult = approvalService.approve(additionalAnalysis.id());

            Document document = documentRepository.findByDriveFileId(driveFileId).orElseThrow();
            DocumentAnalysis analysis = analysisRepository.findById(result.analysisId()).orElseThrow();
            assertTrue(additionalResult.analysisId() != result.analysisId());
            assertEquals(2, analysisRepository.findByDocumentId(document.id()).size());
            assertEquals(document.id(), analysisRepository.findById(additionalResult.analysisId())
                    .orElseThrow().documentId());
            List<DocumentChunk> chunks = chunkRepository.findByAnalysisId(result.analysisId());
            var vocabulary = vocabularyRepository.findByFilters(1, null, result.analysisId(), null).getFirst();
            var grammar = grammarRepository.findByFilters(1, result.analysisId(), null).getFirst();

            assertEquals(document.id(), analysis.documentId());
            assertEquals(3, analysis.pageStart());
            assertEquals(4, analysis.pageEnd());
            assertEquals(List.of(2), analysis.lessonNumbers());
            assertFalse(analysis.wholeDocument());
            assertEquals(1, chunks.size());
            assertEquals(0, chunks.getFirst().chunkIndex());
            assertEquals(3072, chunks.getFirst().embedding().length);
            assertEquals("gemini-embedding-001", chunks.getFirst().embeddingModel());
            assertEquals(result.analysisId(), vocabulary.analysisId());
            assertEquals(3072, vocabularyEmbeddingRepository.findByVocabularyId(vocabulary.id())
                    .orElseThrow().embedding().length);
            assertEquals(result.analysisId(), grammar.analysisId());
            assertEquals(3072, grammarEmbeddingRepository.findByGrammarId(grammar.id())
                    .orElseThrow().embedding().length);
            assertTrue(pendingAnalysisService.find(pending.id()).isEmpty());
        } finally {
            cleanup(driveFileId, pending.id());
        }
    }

    @Test
    void givenApprovedTextAnalysis_whenPersisting_thenSavesDocumentlessAnalysisChunksAndKnowledge() {
        String suffix = UUID.randomUUID().toString();
        String word = "text-word-" + suffix;
        String grammarTitle = "text-rule-" + suffix;
        String chunkContent = "Pasted text chunk " + suffix;
        PendingAnalysis pending = registerDocumentless(word, grammarTitle, chunkContent);
        Long analysisId = null;

        try {
            AnalysisApprovalResult result = approvalService.approve(pending.id());
            analysisId = result.analysisId();

            DocumentAnalysis analysis = analysisRepository.findById(result.analysisId()).orElseThrow();
            assertNull(analysis.documentId());
            assertEquals(1, result.savedChunkCount());
            assertEquals(1, chunkRepository.findByAnalysisId(result.analysisId()).size());
            assertEquals(result.analysisId(), vocabularyRepository
                    .findByFilters(1, null, result.analysisId(), null).getFirst().analysisId());
            assertEquals(result.analysisId(), grammarRepository
                    .findByFilters(1, result.analysisId(), null).getFirst().analysisId());
            assertTrue(pendingAnalysisService.find(pending.id()).isEmpty());
        } finally {
            cleanupDocumentless(analysisId, word, grammarTitle, pending.id());
        }
    }

    @Test
    void givenRejectedTextAnalysis_whenRejecting_thenPersistsNoAnalysisChunksOrKnowledge() {
        String suffix = UUID.randomUUID().toString();
        String word = "rejected-word-" + suffix;
        String grammarTitle = "rejected-rule-" + suffix;
        String chunkContent = "Rejected pasted text chunk " + suffix;
        long documentlessAnalysisCountBefore = countDocumentlessAnalyses();
        PendingAnalysis pending = registerDocumentless(word, grammarTitle, chunkContent);

        approvalService.reject(pending.id());

        assertTrue(pendingAnalysisService.find(pending.id()).isEmpty());
        assertEquals(documentlessAnalysisCountBefore, countDocumentlessAnalyses());
        assertEquals(0, countChunksByContent(chunkContent));
        assertTrue(vocabularyRepository.findByLanguageIdAndNormalizedWordAndWordTypeId(
                1, word.toLowerCase(Locale.ROOT), wordTypeRepository.findIdByName("VERB").orElseThrow()).isEmpty());
        assertTrue(grammarRepository.findByLanguageIdAndNormalizedTitle(
                1, grammarTitle.toLowerCase(Locale.ROOT)).isEmpty());
    }

    @Test
    void givenInvalidGrammar_whenApproving_thenRollsBackAllWritesAndRestoresPendingItem() {
        String suffix = UUID.randomUUID().toString();
        String driveFileId = "approval-rollback-" + suffix;
        PendingAnalysis pending = register(driveFileId, "word-" + suffix, " ");

        try {
            assertThrows(IllegalArgumentException.class, () -> approvalService.approve(pending.id()));

            assertTrue(documentRepository.findByDriveFileId(driveFileId).isEmpty());
            assertTrue(pendingAnalysisService.find(pending.id()).isPresent());
            assertEquals(PendingAnalysis.State.PENDING_APPROVAL,
                    pendingAnalysisService.find(pending.id()).orElseThrow().state());
            assertTrue(vocabularyRepository.findByLanguageIdAndNormalizedWordAndWordTypeId(
                    1, ("word-" + suffix).toLowerCase(Locale.ROOT),
                    wordTypeRepository.findIdByName("NOUN").orElseThrow()).isEmpty());
        } finally {
            cleanup(driveFileId, pending.id());
        }
    }

    @Test
    void givenMixedExistingAndNewVocabulary_whenApproving_thenSkipsDuplicateAndPersistsRemainingAnalysis() {
        String suffix = UUID.randomUUID().toString();
        String driveFileId = "approval-duplicate-vocabulary-" + suffix;
        String existingWord = "existing-" + suffix;
        String newWord = "new-" + suffix;
        String existingGrammarTitle = "existing-rule-" + suffix;
        long nounTypeId = wordTypeRepository.findIdByName("NOUN").orElseThrow();
        Vocabulary existing = vocabularyRepository.save(new Vocabulary(
                null, 1, nounTypeId, null, existingWord, existingWord.toLowerCase(Locale.ROOT),
                null, null, List.of("existing translation"), List.of(), Instant.now(), Instant.now()));
        Grammar existingGrammar = grammarRepository.save(new Grammar(null, 1, null, existingGrammarTitle,
                existingGrammarTitle.toLowerCase(Locale.ROOT), "Existing explanation", Instant.now(), Instant.now()));
        PendingAnalysis pending = registerWithWords(driveFileId, List.of(existingWord, newWord), existingGrammarTitle);

        try {
            AnalysisApprovalResult result = approvalService.approve(pending.id());

            Document document = documentRepository.findByDriveFileId(driveFileId).orElseThrow();
            DocumentAnalysis analysis = analysisRepository.findById(result.analysisId()).orElseThrow();
            assertEquals(1, result.savedVocabularyCount());
            assertEquals(1, result.savedChunkCount());
            assertEquals(0, result.savedGrammarCount());
            assertEquals(existing.id(), vocabularyRepository
                    .findByLanguageIdAndNormalizedWordAndWordTypeId(1, existingWord.toLowerCase(Locale.ROOT), nounTypeId)
                    .orElseThrow().id());
            assertTrue(vocabularyRepository.findByLanguageIdAndNormalizedWordAndWordTypeId(
                    1, newWord.toLowerCase(Locale.ROOT), nounTypeId).isPresent());
            assertTrue(grammarRepository.findByLanguageIdAndNormalizedTitle(1,
                    existingGrammarTitle.toLowerCase(Locale.ROOT)).orElseThrow().analysisId() == null);
            assertEquals(document.id(), analysis.documentId());
            assertEquals(1, chunkRepository.findByAnalysisId(result.analysisId()).size());
        } finally {
            cleanup(driveFileId, pending.id());
            vocabularyRepository.deleteById(existing.id());
            grammarRepository.deleteById(existingGrammar.id());
        }
    }

    private PendingAnalysis register(String driveFileId, String word, String grammarTitle) {
        return registerWithWords(driveFileId, List.of(word), grammarTitle);
    }

    private PendingAnalysis registerWithWords(String driveFileId, List<String> words, String grammarTitle) {
        PreparedDocumentAnalysis prepared = new PreparedDocumentAnalysis(
                1,
                words.stream().map(word -> new PreparedDocumentAnalysis.PreparedVocabulary(
                        word, "NOUN", null, null, List.of("translation"), List.of(),
                        vector(0.1f), "gemini-embedding-001")).toList(),
                List.of(new PreparedDocumentAnalysis.PreparedGrammar(
                        grammarTitle, "Explanation", vector(0.2f), "gemini-embedding-001")),
                List.of(new PreparedDocumentAnalysis.EmbeddedDocumentChunk(
                        new PreparedDocumentChunk(0, "Document text", 3, List.of(2)),
                        vector(0.3f), "gemini-embedding-001")));
        return pendingAnalysisService.register(
                new DriveFileMetadata(driveFileId, "Book", "text/plain", null, 100L),
                DocumentScopeRequest.pageRange(3, 4),
                prepared);
    }

    private PendingAnalysis registerDocumentless(String word, String grammarTitle, String chunkContent) {
        PreparedDocumentAnalysis prepared = new PreparedDocumentAnalysis(
                1,
                List.of(new PreparedDocumentAnalysis.PreparedVocabulary(
                        word, "VERB", null, null, List.of("translation"), List.of(),
                        vector(0.1f), "gemini-embedding-001")),
                List.of(new PreparedDocumentAnalysis.PreparedGrammar(
                        grammarTitle, "Explanation", vector(0.2f), "gemini-embedding-001")),
                List.of(new PreparedDocumentAnalysis.EmbeddedDocumentChunk(
                        new PreparedDocumentChunk(0, chunkContent, null, null),
                        vector(0.3f), "gemini-embedding-001")));
        return pendingAnalysisService.register(prepared);
    }

    private long countDocumentlessAnalyses() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM document_analysis WHERE document_id IS NULL", Long.class);
    }

    private int countChunksByContent(String content) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM document_chunk WHERE content = ?", Integer.class, content);
    }

    private void cleanupDocumentless(Long analysisId, String word, String grammarTitle, String pendingId) {
        pendingAnalysisService.find(pendingId).ifPresent(ignored -> {
            pendingAnalysisService.claimForRejection(pendingId);
            pendingAnalysisService.completeRejection(pendingId);
        });
        vocabularyRepository.findByLanguageIdAndNormalizedWordAndWordTypeId(
                1, word.toLowerCase(Locale.ROOT), wordTypeRepository.findIdByName("VERB").orElseThrow())
                .ifPresent(vocabulary -> vocabularyRepository.deleteById(vocabulary.id()));
        grammarRepository.findByLanguageIdAndNormalizedTitle(1, grammarTitle.toLowerCase(Locale.ROOT))
                .ifPresent(grammar -> grammarRepository.deleteById(grammar.id()));
        if (analysisId != null) {
            analysisRepository.deleteById(analysisId);
        }
    }

    private float[] vector(float value) {
        float[] vector = new float[3072];
        Arrays.fill(vector, value);
        return vector;
    }

    private void cleanup(String driveFileId, String pendingId) {
        pendingAnalysisService.find(pendingId).ifPresent(ignored -> {
            pendingAnalysisService.claimForRejection(pendingId);
            pendingAnalysisService.completeRejection(pendingId);
        });
        documentRepository.findByDriveFileId(driveFileId).ifPresent(document -> {
            List<DocumentAnalysis> analyses = analysisRepository.findByDocumentId(document.id());
            for (DocumentAnalysis analysis : analyses) {
                vocabularyRepository.findByFilters(1, null, analysis.id(), null)
                        .forEach(vocabulary -> vocabularyRepository.deleteById(vocabulary.id()));
                grammarRepository.findByFilters(1, analysis.id(), null)
                        .forEach(grammar -> grammarRepository.deleteById(grammar.id()));
            }
            documentRepository.deleteById(document.id());
        });
    }
}
