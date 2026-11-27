package com.fkhr.languagemate.infrastructure.persistence.knowledge.integration;

import com.fkhr.languagemate.LanguageMateApplication;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.knowledge.repository.GrammarRepository;
import com.fkhr.languagemate.knowledge.repository.VocabularyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(classes = LanguageMateApplication.class)
@ActiveProfiles({"local", "postgres-test"})
@EnabledIfSystemProperty(named = "languagemate.postgres.integration", matches = "true")
class KnowledgeConstraintsIntegrationTest {

    @Autowired
    private VocabularyRepository vocabularyRepository;

    @Autowired
    private GrammarRepository grammarRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void enforcesKnowledgeUniquenessRequiredWordTypeAndVectorDimensions() {
        String token = UUID.randomUUID().toString();
        String normalizedWord = "constraint-" + token;
        String normalizedTitle = "constraint-rule-" + token;
        try {
            long nounTypeId = jdbcTemplate.queryForObject(
                    "SELECT id FROM word_type WHERE name = 'NOUN'", Long.class);
            Vocabulary vocabulary = vocabularyRepository.save(new Vocabulary(
                    null, 1, nounTypeId, null, "word " + token, normalizedWord,
                    null, null, List.of("translation"), List.of(), null, null));
            assertThrows(DataIntegrityViolationException.class, () -> vocabularyRepository.save(new Vocabulary(
                    null, 1, nounTypeId, null, "duplicate " + token, normalizedWord,
                    null, null, List.of("translation"), List.of(), null, null)));

            Grammar grammar = grammarRepository.save(new Grammar(
                    null, 1, null, "Rule " + token, normalizedTitle, "Explanation", null, null));
            assertThrows(DataIntegrityViolationException.class, () -> grammarRepository.save(new Grammar(
                    null, 1, null, "Duplicate rule " + token, normalizedTitle, "Explanation", null, null)));

            assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                    "INSERT INTO vocabulary (language_id, word_type_id, word, normalized_word, "
                            + "translations, examples, updated_at) "
                            + "VALUES (1, NULL, ?, ?, ARRAY['translation']::text[], ARRAY[]::text[], NOW())",
                    "missing word type " + token,
                    "missing-word-type-" + token));

            assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                    "INSERT INTO vocabulary_embedding (vocabulary_id, embedding, embedding_model) "
                            + "VALUES (?, CAST('[1,0,0]' AS vector), 'invalid-dimension')",
                    vocabulary.id()));

            assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                    "INSERT INTO grammar_embedding (grammar_id, embedding, embedding_model) "
                            + "VALUES (?, CAST('[1,0,0]' AS vector), 'invalid-dimension')",
                    grammar.id()));
        } finally {
            jdbcTemplate.update("DELETE FROM vocabulary WHERE normalized_word = ?", normalizedWord);
            jdbcTemplate.update("DELETE FROM grammar WHERE normalized_title = ?", normalizedTitle);
        }
    }
}
