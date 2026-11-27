package com.fkhr.languagemate.infrastructure.persistence.semantic.adapter;

import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaGrammarRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class GrammarSemanticSearchAdapterTest {

    @Test
    void rejectsInvalidLimitBeforeQuerying() {
        NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
        JpaGrammarRepository repository = mock(JpaGrammarRepository.class);
        GrammarSemanticSearchAdapter adapter = new GrammarSemanticSearchAdapter(jdbc, repository);
        float[] vector = new float[3072];
        vector[0] = 1.0f;

        assertThrows(IllegalArgumentException.class,
                () -> adapter.findSimilar(vector, 1, null, null, 0));
        verifyNoInteractions(jdbc, repository);
    }
}
