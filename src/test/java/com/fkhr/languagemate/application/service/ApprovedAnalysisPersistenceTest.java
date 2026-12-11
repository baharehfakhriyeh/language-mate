package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.application.pending.PendingAnalysis;
import com.fkhr.languagemate.application.workflow.documentanalysis.PreparedDocumentAnalysis;
import com.fkhr.languagemate.document.management.DocumentManagement;
import com.fkhr.languagemate.document.management.model.Document;
import com.fkhr.languagemate.document.management.model.DocumentAnalysis;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.document.processing.DocumentScopeRequest;
import com.fkhr.languagemate.document.processing.PreparedDocumentChunk;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import com.fkhr.languagemate.knowledge.GrammarManagement;
import com.fkhr.languagemate.knowledge.VocabularyManagement;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

class ApprovedAnalysisPersistenceTest {

    @Test
    void givenUserTextPendingAnalysis_whenPersisting_thenSavesAnalysisAndKnowledgeWithoutCreatingDocument() {
        DocumentManagement documents = mock(DocumentManagement.class);
        VocabularyManagement vocabulary = mock(VocabularyManagement.class);
        GrammarManagement grammar = mock(GrammarManagement.class);
        when(documents.saveAnalysis(any())).thenAnswer(invocation -> {
            DocumentAnalysis analysis = invocation.getArgument(0);
            return new DocumentAnalysis(42L, analysis.documentId(), analysis.pageStart(), analysis.pageEnd(),
                    analysis.lessonNumbers(), analysis.wholeDocument(), analysis.createdAt());
        });
        when(vocabulary.resolveWordTypeId("VERB")).thenReturn(8L);
        when(vocabulary.createWithPreparedEmbeddingIfAbsent(any(), any(), any())).thenReturn(Optional.of(
                new Vocabulary(1L, 1, 8L, 42L, "essen", "essen", null, null,
                        List.of("to eat"), List.of(), null, null)));
        var prepared = new PreparedDocumentAnalysis(1,
                List.of(new PreparedDocumentAnalysis.PreparedVocabulary("essen", "VERB", null, null,
                        List.of("to eat"), List.of(), new float[]{0.1f}, "embedding-model")),
                List.of(), List.of(new PreparedDocumentAnalysis.EmbeddedDocumentChunk(
                        new PreparedDocumentChunk(0, "gut, essen", null, null), new float[]{0.2f}, "embedding-model")));
        var pending = new PendingAnalysis("pending-text", null, null, prepared, PendingAnalysis.State.APPROVING);

        var result = new ApprovedAnalysisPersistence(documents, vocabulary, grammar).persist(pending);

        assertEquals(42L, result.analysisId());
        ArgumentCaptor<DocumentAnalysis> analysisCaptor = ArgumentCaptor.forClass(DocumentAnalysis.class);
        verify(documents).saveAnalysis(analysisCaptor.capture());
        assertEquals(null, analysisCaptor.getValue().documentId());
        assertEquals(true, analysisCaptor.getValue().wholeDocument());
        verify(documents).saveChunks(any());
        verifyNoInteractions(grammar);
    }

    @Test
    void givenClaimedPageAnalysis_whenPersisting_thenMapsScopeChunksKnowledgeAndPreparedVectors() {
        DocumentManagement documentManagement = mock(DocumentManagement.class);
        VocabularyManagement vocabularyManagement = mock(VocabularyManagement.class);
        GrammarManagement grammarManagement = mock(GrammarManagement.class);
        when(documentManagement.findOrCreate(any())).thenReturn(
                new Document(12L, "drive-12", "Book", "text/plain", null, 100L, null));
        when(documentManagement.saveAnalysis(any())).thenAnswer(invocation -> {
            DocumentAnalysis analysis = invocation.getArgument(0);
            return new DocumentAnalysis(42L, analysis.documentId(), analysis.pageStart(), analysis.pageEnd(),
                    analysis.lessonNumbers(), analysis.wholeDocument(), analysis.createdAt());
        });
        when(vocabularyManagement.resolveWordTypeId("NOUN")).thenReturn(7L);
        when(vocabularyManagement.createWithPreparedEmbeddingIfAbsent(any(), any(), any()))
                .thenReturn(Optional.of(new Vocabulary(1L, 1, 7L, 42L, "Haus", "haus", "das", "Häuser",
                        List.of("house"), List.of(), null, null)));
        when(grammarManagement.createWithPreparedEmbeddingIfAbsent(any(), any(), any()))
                .thenReturn(Optional.of(new Grammar(1L, 1, 42L, "Word order", "word order",
                        "Explanation", null, null)));
        ApprovedAnalysisPersistence persistence = new ApprovedAnalysisPersistence(
                documentManagement, vocabularyManagement, grammarManagement);
        PendingAnalysis pending = pendingAnalysis();

        AnalysisApprovalResult result = persistence.persist(pending);

        assertEquals(new AnalysisApprovalResult(42L, 1, 1, 1), result);
        ArgumentCaptor<DocumentAnalysis> analysisCaptor = ArgumentCaptor.forClass(DocumentAnalysis.class);
        verify(documentManagement).saveAnalysis(analysisCaptor.capture());
        DocumentAnalysis savedAnalysis = analysisCaptor.getValue();
        assertEquals(12L, savedAnalysis.documentId());
        assertEquals(3, savedAnalysis.pageStart());
        assertEquals(5, savedAnalysis.pageEnd());
        assertEquals(List.of(1, 2), savedAnalysis.lessonNumbers());
        assertFalse(savedAnalysis.wholeDocument());

        ArgumentCaptor<List<DocumentChunk>> chunksCaptor = ArgumentCaptor.captor();
        verify(documentManagement).saveChunks(chunksCaptor.capture());
        DocumentChunk chunk = chunksCaptor.getValue().getFirst();
        assertEquals(42L, chunk.analysisId());
        assertEquals(3, chunk.pageNumber());
        assertEquals(List.of(2, 1), chunk.lessonNumbers());
        assertEquals("chunk-model", chunk.embeddingModel());

        ArgumentCaptor<Vocabulary> vocabularyCaptor = ArgumentCaptor.forClass(Vocabulary.class);
        ArgumentCaptor<float[]> vocabularyEmbeddingCaptor = ArgumentCaptor.forClass(float[].class);
        verify(vocabularyManagement).createWithPreparedEmbeddingIfAbsent(
                vocabularyCaptor.capture(), vocabularyEmbeddingCaptor.capture(), org.mockito.ArgumentMatchers.eq("vocab-model"));
        assertEquals(7L, vocabularyCaptor.getValue().wordTypeId());
        assertEquals(42L, vocabularyCaptor.getValue().analysisId());
        assertEquals("Haus", vocabularyCaptor.getValue().word());
        assertEquals(0.5f, vocabularyEmbeddingCaptor.getValue()[0]);

        ArgumentCaptor<Grammar> grammarCaptor = ArgumentCaptor.forClass(Grammar.class);
        ArgumentCaptor<float[]> grammarEmbeddingCaptor = ArgumentCaptor.forClass(float[].class);
        verify(grammarManagement).createWithPreparedEmbeddingIfAbsent(
                grammarCaptor.capture(), grammarEmbeddingCaptor.capture(), org.mockito.ArgumentMatchers.eq("grammar-model"));
        assertEquals(42L, grammarCaptor.getValue().analysisId());
        assertEquals("Word order", grammarCaptor.getValue().title());
        assertEquals(0.7f, grammarEmbeddingCaptor.getValue()[0]);
    }

    private PendingAnalysis pendingAnalysis() {
        PreparedDocumentChunk source = new PreparedDocumentChunk(0, "Das Haus.", 3, List.of(2, 1));
        PreparedDocumentAnalysis prepared = new PreparedDocumentAnalysis(
                1,
                List.of(new PreparedDocumentAnalysis.PreparedVocabulary(
                        "Haus", "NOUN", "das", "Häuser", List.of("house"), List.of(),
                        new float[]{0.5f}, "vocab-model")),
                List.of(new PreparedDocumentAnalysis.PreparedGrammar(
                        "Word order", "Explanation", new float[]{0.7f}, "grammar-model")),
                List.of(new PreparedDocumentAnalysis.EmbeddedDocumentChunk(
                        source, new float[]{0.9f}, "chunk-model")));
        return new PendingAnalysis(
                "pending-1",
                new DriveFileMetadata("drive-12", "Book", "text/plain", null, 100L),
                DocumentScopeRequest.pageRange(3, 5),
                prepared,
                PendingAnalysis.State.APPROVING);
    }
}
