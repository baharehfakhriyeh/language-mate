package com.fkhr.languagemate.infrastructure.persistence.knowledge.adapter;

import com.fkhr.languagemate.infrastructure.persistence.entity.WordTypeEntity;
import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaWordTypeRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WordTypeRepositoryAdapterTest {

    @Test
    void givenKnownWordType_whenFindingIdByName_thenReturnsDatabaseGeneratedId() {
        JpaWordTypeRepository repository = mock(JpaWordTypeRepository.class);
        when(repository.findByName("NOUN")).thenReturn(Optional.of(new WordTypeEntity(17L, "NOUN")));
        WordTypeRepositoryAdapter adapter = new WordTypeRepositoryAdapter(repository);

        assertEquals(Optional.of(17L), adapter.findIdByName("NOUN"));
    }

    @Test
    void givenUnknownWordType_whenFindingIdByName_thenReturnsEmpty() {
        JpaWordTypeRepository repository = mock(JpaWordTypeRepository.class);
        when(repository.findByName("UNKNOWN")).thenReturn(Optional.empty());
        WordTypeRepositoryAdapter adapter = new WordTypeRepositoryAdapter(repository);

        assertTrue(adapter.findIdByName("UNKNOWN").isEmpty());
    }
}
