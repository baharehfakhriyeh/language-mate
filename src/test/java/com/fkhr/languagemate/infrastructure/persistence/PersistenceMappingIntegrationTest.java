package com.fkhr.languagemate.infrastructure.persistence;

import com.fkhr.languagemate.LanguageMateApplication;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentAnalysisEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentChunkEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.GrammarEmbeddingEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.GrammarEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.LanguageEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.VocabularyEmbeddingEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.VocabularyEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.WordTypeEntity;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(classes = LanguageMateApplication.class)
@Transactional
@ActiveProfiles({"local", "postgres-test"})
@EnabledIfSystemProperty(named = "languagemate.postgres.integration", matches = "true")
class PersistenceMappingIntegrationTest {

    @Autowired
    private EntityManager entityManager;

    @Test
    void persistsAndLoadsPostgresArraysAndPgvectorValues() {
        String uniqueToken = UUID.randomUUID().toString();
        float[] expectedVector = new float[3072];
        expectedVector[0] = 0.125f;
        expectedVector[3071] = -0.25f;

        DocumentEntity document = new DocumentEntity(
                null,
                "p2t3-" + uniqueToken,
                "P2-T3 mapping check",
                "text/plain",
                null,
                null,
                null);
        entityManager.persist(document);

        DocumentAnalysisEntity analysis = new DocumentAnalysisEntity(
                null,
                document,
                1,
                3,
                List.of(2, 3),
                false,
                null);
        entityManager.persist(analysis);

        LanguageEntity german = entityManager.getReference(LanguageEntity.class, 1);
        WordTypeEntity noun = entityManager.getReference(WordTypeEntity.class, 1L);
        VocabularyEntity vocabulary = new VocabularyEntity(
                null,
                german,
                noun,
                analysis,
                "p2t3-" + uniqueToken,
                "p2t3-" + uniqueToken,
                null,
                null,
                List.of("mapping test"),
                List.of("Example sentence."),
                null,
                Instant.now());
        entityManager.persist(vocabulary);

        VocabularyEmbeddingEntity vocabularyEmbedding = new VocabularyEmbeddingEntity(
                null,
                vocabulary,
                expectedVector,
                "test-model",
                null);
        entityManager.persist(vocabularyEmbedding);

        GrammarEntity grammar = new GrammarEntity(
                null,
                german,
                analysis,
                "P2-T3 " + uniqueToken,
                "p2-t3 " + uniqueToken,
                "Mapping test explanation.",
                null,
                Instant.now());
        entityManager.persist(grammar);

        GrammarEmbeddingEntity grammarEmbedding = new GrammarEmbeddingEntity(
                null,
                grammar,
                expectedVector,
                "test-model",
                null);
        entityManager.persist(grammarEmbedding);

        DocumentChunkEntity chunk = new DocumentChunkEntity(
                null,
                analysis,
                "Mapping test content.",
                expectedVector,
                "test-model",
                0,
                1,
                List.of(2),
                null);
        entityManager.persist(chunk);
        entityManager.flush();

        Long vocabularyId = vocabulary.getId();
        Long grammarId = grammar.getId();
        Long analysisId = analysis.getId();
        Long chunkId = chunk.getId();
        entityManager.clear();

        VocabularyEntity loadedVocabulary = entityManager.find(VocabularyEntity.class, vocabularyId);
        assertEquals(List.of("mapping test"), loadedVocabulary.getTranslations());
        assertEquals(List.of("Example sentence."), loadedVocabulary.getExamples());

        DocumentAnalysisEntity loadedAnalysis = entityManager.find(DocumentAnalysisEntity.class, analysisId);
        assertEquals(List.of(2, 3), loadedAnalysis.getLessonNumbers());

        DocumentChunkEntity loadedChunk = entityManager.find(DocumentChunkEntity.class, chunkId);
        assertEquals(List.of(2), loadedChunk.getLessonNumbers());
        assertArrayEquals(expectedVector, loadedChunk.getEmbedding());

        VocabularyEmbeddingEntity loadedVocabularyEmbedding = entityManager.find(
                VocabularyEmbeddingEntity.class,
                vocabularyId);
        assertArrayEquals(expectedVector, loadedVocabularyEmbedding.getEmbedding());
        assertNotNull(loadedVocabularyEmbedding.getCreatedAt());

        GrammarEmbeddingEntity loadedGrammarEmbedding = entityManager.find(
                GrammarEmbeddingEntity.class,
                grammarId);
        assertArrayEquals(expectedVector, loadedGrammarEmbedding.getEmbedding());
        assertNotNull(loadedGrammarEmbedding.getCreatedAt());

        assertEquals(3072, loadedChunk.getEmbedding().length);
        assertEquals(-0.25f, loadedChunk.getEmbedding()[3071]);
    }
}
