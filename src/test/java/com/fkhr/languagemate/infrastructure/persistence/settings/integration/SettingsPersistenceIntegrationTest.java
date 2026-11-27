package com.fkhr.languagemate.infrastructure.persistence.settings.integration;

import com.fkhr.languagemate.LanguageMateApplication;
import com.fkhr.languagemate.application.settings.SettingsRepository;
import com.fkhr.languagemate.application.settings.model.Setting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = LanguageMateApplication.class)
@ActiveProfiles({"local", "postgres-test"})
@EnabledIfSystemProperty(named = "languagemate.postgres.integration", matches = "true")
class SettingsPersistenceIntegrationTest {

    @Autowired
    private SettingsRepository settingsRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void savesUpdatesAndRetrievesSettings() {
        String key = "p2t4." + UUID.randomUUID();
        try {
            Setting created = settingsRepository.save(new Setting(key, "first", null));
            assertNotNull(created.updatedAt());
            assertEquals("first", settingsRepository.findByKey(key).orElseThrow().value());

            Setting updated = settingsRepository.save(new Setting(key, "second", created.updatedAt()));
            assertNotNull(updated.updatedAt());
            assertEquals("second", settingsRepository.findByKey(key).orElseThrow().value());
            assertTrue(settingsRepository.findAll().stream().anyMatch(setting -> setting.key().equals(key)));
        } finally {
            jdbcTemplate.update("DELETE FROM settings WHERE key = ?", key);
        }
    }
}
