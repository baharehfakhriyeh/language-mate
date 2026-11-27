package com.fkhr.languagemate.infrastructure.persistence.semantic.adapter;

import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaVocabularyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class VocabularySemanticSearchAdapterTest {

    @Test
    void rejectsIncorrectEmbeddingDimensionBeforeQuerying() {
        NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
        JpaVocabularyRepository repository = mock(JpaVocabularyRepository.class);
        VocabularySemanticSearchAdapter adapter = new VocabularySemanticSearchAdapter(jdbc, repository);

        assertThrows(IllegalArgumentException.class,
                () -> adapter.findSimilar(new float[1], 1, null, null, null, 5));
        verifyNoInteractions(jdbc, repository);
    }
}
