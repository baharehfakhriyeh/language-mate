package com.fkhr.languagemate.infrastructure.persistence.semantic.adapter;

import com.fkhr.languagemate.infrastructure.persistence.document.repository.JpaDocumentChunkRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class DocumentChunkSemanticSearchAdapterTest {

    @Test
    void rejectsNonFiniteEmbeddingValuesBeforeQuerying() {
        NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
        JpaDocumentChunkRepository repository = mock(JpaDocumentChunkRepository.class);
        DocumentChunkSemanticSearchAdapter adapter = new DocumentChunkSemanticSearchAdapter(jdbc, repository);
        float[] vector = new float[3072];
        vector[0] = Float.NaN;

        assertThrows(IllegalArgumentException.class,
                () -> adapter.findSimilar(vector, null, null, null, null, 5));
        verifyNoInteractions(jdbc, repository);
    }
}
