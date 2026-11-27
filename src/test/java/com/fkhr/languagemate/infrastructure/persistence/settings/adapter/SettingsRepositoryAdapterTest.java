package com.fkhr.languagemate.infrastructure.persistence.settings.adapter;

import com.fkhr.languagemate.application.settings.model.Setting;
import com.fkhr.languagemate.infrastructure.persistence.entity.SettingEntity;
import com.fkhr.languagemate.infrastructure.persistence.settings.repository.JpaSettingsRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SettingsRepositoryAdapterTest {

    @Test
    void mapsSettingKeyValueAndTimestamp() {
        Instant updatedAt = Instant.parse("2026-01-01T00:00:00Z");
        JpaSettingsRepository repository = mock(JpaSettingsRepository.class);
        when(repository.findById("active_language")).thenReturn(
                Optional.of(new SettingEntity("active_language", "1", updatedAt)));

        Setting actual = new SettingsRepositoryAdapter(repository).findByKey("active_language").orElseThrow();

        assertEquals(new Setting("active_language", "1", updatedAt), actual);
    }
}
