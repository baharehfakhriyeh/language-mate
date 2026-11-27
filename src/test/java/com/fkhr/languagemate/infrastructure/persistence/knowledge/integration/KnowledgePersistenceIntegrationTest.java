package com.fkhr.languagemate.infrastructure.persistence.knowledge.integration;

import com.fkhr.languagemate.LanguageMateApplication;
import com.fkhr.languagemate.document.management.model.Document;
import com.fkhr.languagemate.document.management.model.DocumentAnalysis;
import com.fkhr.languagemate.document.management.repository.DocumentAnalysisRepository;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = LanguageMateApplication.class)
@ActiveProfiles({"local", "postgres-test"})
@EnabledIfSystemProperty(named = "languagemate.postgres.integration", matches = "true")
class KnowledgePersistenceIntegrationTest {

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private DocumentAnalysisRepository analysisRepository;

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
    void persistsAndFiltersVocabularyGrammarAndEmbeddings() {
        String token = UUID.randomUUID().toString();
        String driveFileId = "p2t4-knowledge-" + token;
        try {
            long nounTypeId = jdbcTemplate.queryForObject(
                    "SELECT id FROM word_type WHERE name = 'NOUN'", Long.class);
            Document document = documentRepository.save(new Document(
                    null, driveFileId, "Knowledge persistence", "text/plain", null, 20L, null));
            DocumentAnalysis analysis = analysisRepository.save(new DocumentAnalysis(
                    null, document.id(), 1, 2, List.of(2), false, null));

            Vocabulary word = vocabularyRepository.save(new Vocabulary(
                    null, 1, nounTypeId, analysis.id(), "Wort " + token, "wort-" + token,
                    null, null, List.of("word"), List.of("Das Wort."), null, null));
            assertNotNull(word.id());
            assertNotNull(word.createdAt());
            assertNotNull(word.updatedAt());
            assertEquals(List.of("Das Wort."), word.examples());
            assertTrue(vocabularyRepository.findByLanguageIdAndNormalizedWordAndWordTypeId(
                    1, "wort-" + token, nounTypeId).isPresent());
            assertEquals(List.of(word.id()), vocabularyRepository.findByFilters(
                    1, nounTypeId, analysis.id(), 2).stream().map(Vocabulary::id).toList());

            float[] vector = vector(1.0f);
            vocabularyEmbeddingRepository.save(new VocabularyEmbedding(
                    word.id(), vector, "integration-test", null));
            vocabularyEmbeddingRepository.save(new VocabularyEmbedding(
                    word.id(), vector, "integration-test-updated", null));
            VocabularyEmbedding savedVocabularyEmbedding = vocabularyEmbeddingRepository
                    .findByVocabularyId(word.id()).orElseThrow();
            assertNotNull(savedVocabularyEmbedding.createdAt());
            assertEquals("integration-test-updated", savedVocabularyEmbedding.embeddingModel());
            assertEquals(vector.length, savedVocabularyEmbedding.embedding().length);

            Grammar grammar = grammarRepository.save(new Grammar(
                    null, 1, analysis.id(), "Rule " + token, "rule-" + token,
                    "An explanation.", null, null));
            assertNotNull(grammar.createdAt());
            assertNotNull(grammar.updatedAt());
            assertTrue(grammarRepository.findByLanguageIdAndNormalizedTitle(1, "rule-" + token).isPresent());
            assertEquals(List.of(grammar.id()), grammarRepository.findByFilters(
                    1, analysis.id(), 2).stream().map(Grammar::id).toList());

            grammarEmbeddingRepository.save(new GrammarEmbedding(
                    grammar.id(), vector, "integration-test", null));
            grammarEmbeddingRepository.save(new GrammarEmbedding(
                    grammar.id(), vector, "integration-test-updated", null));
            GrammarEmbedding savedGrammarEmbedding = grammarEmbeddingRepository
                    .findByGrammarId(grammar.id()).orElseThrow();
            assertNotNull(savedGrammarEmbedding.createdAt());
            assertEquals("integration-test-updated", savedGrammarEmbedding.embeddingModel());

            analysisRepository.deleteById(analysis.id());
            assertNull(vocabularyRepository.findById(word.id()).orElseThrow().analysisId());
            assertNull(grammarRepository.findById(grammar.id()).orElseThrow().analysisId());
            assertTrue(vocabularyEmbeddingRepository.findByVocabularyId(word.id()).isPresent());
            assertTrue(grammarEmbeddingRepository.findByGrammarId(grammar.id()).isPresent());
        } finally {
            jdbcTemplate.update("DELETE FROM vocabulary WHERE normalized_word LIKE ?", "%" + token);
            jdbcTemplate.update("DELETE FROM grammar WHERE normalized_title LIKE ?", "%" + token);
            jdbcTemplate.update("DELETE FROM document WHERE drive_file_id = ?", driveFileId);
        }
    }

    private float[] vector(float value) {
        float[] vector = new float[3072];
        vector[0] = value;
        return vector;
    }
}
