package com.fkhr.languagemate.infrastructure.persistence.semantic.integration;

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
import com.fkhr.languagemate.semantic.repository.DocumentChunkSemanticSearchRepository;
import com.fkhr.languagemate.semantic.repository.GrammarSemanticSearchRepository;
import com.fkhr.languagemate.semantic.repository.VocabularySemanticSearchRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(classes = LanguageMateApplication.class)
@ActiveProfiles({"local", "postgres-test"})
@EnabledIfSystemProperty(named = "languagemate.postgres.integration", matches = "true")
class SemanticSearchIntegrationTest {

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
    private VocabularySemanticSearchRepository vocabularySearchRepository;

    @Autowired
    private GrammarSemanticSearchRepository grammarSearchRepository;

    @Autowired
    private DocumentChunkSemanticSearchRepository chunkSearchRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void usesCosineRankingAndRelationalFiltersForAllKnowledgeTypes() {
        String token = UUID.randomUUID().toString();
        String driveFileId = "p2t4-semantic-" + token;
        try {
            long nounTypeId = jdbcTemplate.queryForObject(
                    "SELECT id FROM word_type WHERE name = 'NOUN'", Long.class);
            Document document = documentRepository.save(new Document(
                    null, driveFileId, "Semantic search", "text/plain", null, 12L, null));
            DocumentAnalysis lessonTwo = analysisRepository.save(new DocumentAnalysis(
                    null, document.id(), null, null, List.of(2), false, null));
            DocumentAnalysis lessonThree = analysisRepository.save(new DocumentAnalysis(
                    null, document.id(), null, null, List.of(3), false, null));

            Vocabulary closestWord = saveVocabulary(token, nounTypeId, lessonTwo.id(), "nearest");
            Vocabulary fartherWord = saveVocabulary(token, nounTypeId, lessonTwo.id(), "farther");
            saveVocabulary(token, nounTypeId, lessonThree.id(), "other-lesson");
            vocabularyEmbeddingRepository.save(new VocabularyEmbedding(
                    closestWord.id(), vector(1.0f, 0.0f), "integration-test", null));
            vocabularyEmbeddingRepository.save(new VocabularyEmbedding(
                    fartherWord.id(), vector(0.0f, 1.0f), "integration-test", null));

            Grammar closestGrammar = saveGrammar(token, lessonTwo.id(), "nearest-rule");
            Grammar fartherGrammar = saveGrammar(token, lessonTwo.id(), "farther-rule");
            saveGrammar(token, lessonThree.id(), "other-lesson-rule");
            grammarEmbeddingRepository.save(new GrammarEmbedding(
                    closestGrammar.id(), vector(1.0f, 0.0f), "integration-test", null));
            grammarEmbeddingRepository.save(new GrammarEmbedding(
                    fartherGrammar.id(), vector(0.0f, 1.0f), "integration-test", null));

            List<DocumentChunk> chunks = chunkRepository.saveAll(List.of(
                    new DocumentChunk(null, lessonTwo.id(), "closest", vector(1.0f, 0.0f),
                            "integration-test", 0, 1, List.of(2), null),
                    new DocumentChunk(null, lessonTwo.id(), "farther", vector(0.0f, 1.0f),
                            "integration-test", 1, 1, List.of(2), null),
                    new DocumentChunk(null, lessonThree.id(), "other lesson", vector(1.0f, 0.0f),
                            "integration-test", 0, 1, List.of(3), null)));

            assertEquals(List.of(closestWord.id(), fartherWord.id()), vocabularySearchRepository.findSimilar(
                            vector(1.0f, 0.0f), 1, nounTypeId, lessonTwo.id(), 2, 10).stream()
                    .map(Vocabulary::id).toList());
            assertEquals(List.of(closestGrammar.id(), fartherGrammar.id()), grammarSearchRepository.findSimilar(
                            vector(1.0f, 0.0f), 1, lessonTwo.id(), 2, 10).stream()
                    .map(Grammar::id).toList());
            assertEquals(List.of(chunks.get(0).id(), chunks.get(1).id()), chunkSearchRepository.findSimilar(
                            vector(1.0f, 0.0f), document.id(), lessonTwo.id(), 1, List.of(2), 10).stream()
                    .map(DocumentChunk::id).toList());
        } finally {
            jdbcTemplate.update("DELETE FROM vocabulary WHERE normalized_word LIKE ?", "%" + token);
            jdbcTemplate.update("DELETE FROM grammar WHERE normalized_title LIKE ?", "%" + token);
            jdbcTemplate.update("DELETE FROM document WHERE drive_file_id = ?", driveFileId);
        }
    }

    private Vocabulary saveVocabulary(String token, long wordTypeId, long analysisId, String word) {
        return vocabularyRepository.save(new Vocabulary(
                null, 1, wordTypeId, analysisId, word + " " + token, word + "-" + token,
                null, null, List.of("translation"), List.of("example"), null, null));
    }

    private Grammar saveGrammar(String token, long analysisId, String title) {
        return grammarRepository.save(new Grammar(
                null, 1, analysisId, title + " " + token, title + "-" + token,
                "explanation", null, null));
    }

    private float[] vector(float first, float second) {
        float[] vector = new float[3072];
        vector[0] = first;
        vector[1] = second;
        return vector;
    }
}
