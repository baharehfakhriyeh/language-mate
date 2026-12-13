package com.fkhr.languagemate.infrastructure.persistence.document.integration;

import com.fkhr.languagemate.LanguageMateApplication;
import com.fkhr.languagemate.document.management.model.Document;
import com.fkhr.languagemate.document.management.model.DocumentAnalysis;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.document.management.repository.DocumentAnalysisRepository;
import com.fkhr.languagemate.document.management.repository.DocumentChunkRepository;
import com.fkhr.languagemate.document.management.repository.DocumentRepository;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.GrammarEmbedding;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.knowledge.model.VocabularyEmbedding;
import com.fkhr.languagemate.knowledge.repository.GrammarEmbeddingRepository;
import com.fkhr.languagemate.knowledge.repository.GrammarRepository;
import com.fkhr.languagemate.knowledge.repository.VocabularyEmbeddingRepository;
import com.fkhr.languagemate.knowledge.repository.VocabularyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = LanguageMateApplication.class)
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "languagemate.postgres.integration", matches = "true")
class DocumentPersistenceIntegrationTest {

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
    private JdbcTemplate jdbcTemplate;

    @Test
    void persistsDocumentAnalysisAndChunksThenAppliesDocumentCascade() {
        String token = UUID.randomUUID().toString();
        String driveFileId = "p2t5-document-" + token;
        String normalizedWord = "document-delete-" + token;
        String normalizedTitle = "document-delete-rule-" + token;
        Long documentlessAnalysisId = null;
        try {
            Document document = documentRepository.save(new Document(
                    null, driveFileId, "Document persistence", "text/plain", null, 100L, null));
            assertNotNull(document.createdAt());
            assertEquals(document.id(), documentRepository.findById(document.id()).orElseThrow().id());

            DocumentAnalysis first = analysisRepository.save(new DocumentAnalysis(
                    null, document.id(), 1, 3, List.of(2, 3), false, null));
            DocumentAnalysis second = analysisRepository.save(new DocumentAnalysis(
                    null, document.id(), null, null, null, true, null));
            DocumentAnalysis documentless = analysisRepository.save(new DocumentAnalysis(
                    null, null, null, null, null, true, null));
            documentlessAnalysisId = documentless.id();
            assertEquals(List.of(first.id(), second.id()), analysisRepository.findByDocumentId(document.id())
                    .stream().map(DocumentAnalysis::id).toList());
            assertEquals(List.of(2, 3), analysisRepository.findById(first.id()).orElseThrow().lessonNumbers());
            assertTrue(analysisRepository.findById(second.id()).orElseThrow().wholeDocument());

            long nounTypeId = jdbcTemplate.queryForObject(
                    "SELECT id FROM word_type WHERE name = 'NOUN'", Long.class);
            Vocabulary vocabulary = vocabularyRepository.save(new Vocabulary(
                    null, 1, nounTypeId, first.id(), "document word " + token, normalizedWord,
                    null, null, List.of("translation"), List.of(), null, null));
            Grammar grammar = grammarRepository.save(new Grammar(
                    null, 1, first.id(), "Document rule " + token, normalizedTitle,
                    "Explanation", null, null));
            float[] embedding = new float[3072];
            embedding[0] = 1.0f;
            vocabularyEmbeddingRepository.save(new VocabularyEmbedding(
                    vocabulary.id(), embedding, "integration-test", null));
            grammarEmbeddingRepository.save(new GrammarEmbedding(
                    grammar.id(), embedding, "integration-test", null));

            List<DocumentChunk> saved = chunkRepository.saveAll(List.of(
                    chunk(first.id(), 0, List.of(2, 3)),
                    chunk(first.id(), 1, List.of(3))));
            DocumentChunk documentlessChunk = chunkRepository.saveAll(List.of(
                    chunk(documentless.id(), 0, List.of()))).getFirst();
            assertNotNull(saved.getFirst().createdAt());
            assertEquals(List.of(0, 1), chunkRepository.findByAnalysisId(first.id()).stream()
                    .map(DocumentChunk::chunkIndex).toList());
            assertEquals(List.of(2, 3), chunkRepository.findByAnalysisId(first.id()).getFirst().lessonNumbers());
            assertThrows(DataIntegrityViolationException.class,
                    () -> chunkRepository.saveAll(List.of(chunk(first.id(), 0, List.of(2)))));

            documentRepository.deleteById(document.id());
            assertTrue(analysisRepository.findById(first.id()).isEmpty());
            assertTrue(analysisRepository.findById(second.id()).isEmpty());
            assertTrue(chunkRepository.findByAnalysisId(first.id()).isEmpty());
            assertEquals(documentless.id(), analysisRepository.findById(documentless.id()).orElseThrow().id());
            assertEquals(List.of(documentlessChunk.id()), chunkRepository.findByAnalysisId(documentless.id()).stream()
                    .map(DocumentChunk::id).toList());
            assertTrue(vocabularyRepository.findById(vocabulary.id()).isPresent());
            assertTrue(grammarRepository.findById(grammar.id()).isPresent());
            assertTrue(vocabularyEmbeddingRepository.findByVocabularyId(vocabulary.id()).isPresent());
            assertTrue(grammarEmbeddingRepository.findByGrammarId(grammar.id()).isPresent());
            assertNull(vocabularyRepository.findById(vocabulary.id()).orElseThrow().analysisId());
            assertNull(grammarRepository.findById(grammar.id()).orElseThrow().analysisId());
            analysisRepository.deleteById(documentless.id());
            documentlessAnalysisId = null;
        } finally {
            if (documentlessAnalysisId != null) {
                analysisRepository.deleteById(documentlessAnalysisId);
            }
            jdbcTemplate.update("DELETE FROM vocabulary WHERE normalized_word = ?", normalizedWord);
            jdbcTemplate.update("DELETE FROM grammar WHERE normalized_title = ?", normalizedTitle);
            jdbcTemplate.update("DELETE FROM document WHERE drive_file_id = ?", driveFileId);
        }
    }

    private DocumentChunk chunk(long analysisId, int index, List<Integer> lessonNumbers) {
        float[] vector = new float[3072];
        vector[0] = 1.0f;
        return new DocumentChunk(null, analysisId, "chunk " + index, vector, "integration-test",
                index, index + 1, lessonNumbers, null);
    }
}
