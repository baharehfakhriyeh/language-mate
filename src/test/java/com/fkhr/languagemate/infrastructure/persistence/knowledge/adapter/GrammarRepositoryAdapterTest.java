package com.fkhr.languagemate.infrastructure.persistence.knowledge.adapter;

import com.fkhr.languagemate.infrastructure.persistence.entity.GrammarEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.LanguageEntity;
import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaGrammarRepository;
import com.fkhr.languagemate.knowledge.model.Grammar;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import jakarta.persistence.EntityManager;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GrammarRepositoryAdapterTest {

    @Test
    void mapsGrammarFieldsAndRelationships() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        Instant updatedAt = Instant.parse("2026-01-02T00:00:00Z");
        GrammarEntity entity = new GrammarEntity(
                4L, new LanguageEntity(1, "de", "German", "Deutsch"), null,
                "Rule", "rule", "Explanation", createdAt, updatedAt);
        JpaGrammarRepository repository = mock(JpaGrammarRepository.class);
        when(repository.findById(4L)).thenReturn(Optional.of(entity));

        GrammarRepositoryAdapter adapter = new GrammarRepositoryAdapter(
                repository, mock(NamedParameterJdbcTemplate.class), mock(EntityManager.class));

        assertEquals(new Grammar(4L, 1, null, "Rule", "rule", "Explanation", createdAt, updatedAt),
                adapter.findById(4L).orElseThrow());
    }
}
