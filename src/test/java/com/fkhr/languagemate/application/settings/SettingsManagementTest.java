package com.fkhr.languagemate.application.settings;

import com.fkhr.languagemate.application.settings.model.Setting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SettingsManagementTest {

    private SettingsRepository repository;
    private SettingsManagement settings;

    @BeforeEach
    void setUp() {
        repository = mock(SettingsRepository.class);
        when(repository.findByKey(SettingsManagement.ACTIVE_LANGUAGE_ID_KEY)).thenReturn(Optional.empty());
        when(repository.findByKey(SettingsManagement.ACTIVE_AI_PROVIDER_KEY)).thenReturn(Optional.empty());
        settings = new SettingsManagement(repository,
                new SettingsDefaultsProperties(1, SettingsManagement.ChatProvider.GEMINI));
        settings.initialize();
    }

    @Test
    void readsActiveLanguageId() {
        SettingsManagement initialized = new SettingsManagement(repository,
                new SettingsDefaultsProperties(1, SettingsManagement.ChatProvider.GEMINI));
        when(repository.findByKey(SettingsManagement.ACTIVE_LANGUAGE_ID_KEY))
                .thenReturn(Optional.of(new Setting(SettingsManagement.ACTIVE_LANGUAGE_ID_KEY, "2", null)));
        initialized.initialize();

        assertEquals(2, initialized.getActiveLanguageId());
    }

    @Test
    void readsActiveChatProvider() {
        SettingsManagement initialized = new SettingsManagement(repository,
                new SettingsDefaultsProperties(1, SettingsManagement.ChatProvider.GEMINI));
        when(repository.findByKey(SettingsManagement.ACTIVE_AI_PROVIDER_KEY))
                .thenReturn(Optional.of(new Setting(SettingsManagement.ACTIVE_AI_PROVIDER_KEY, "GROQ", null)));
        initialized.initialize();

        assertEquals(SettingsManagement.ChatProvider.GROQ, initialized.getActiveChatProvider());
    }

    @Test
    void initializesMissingSettingsToDefaults() {
        assertEquals(1, settings.getActiveLanguageId());
        assertEquals(SettingsManagement.ChatProvider.GEMINI, settings.getActiveChatProvider());
        verify(repository).save(new Setting(SettingsManagement.ACTIVE_LANGUAGE_ID_KEY, "1", null));
        verify(repository).save(new Setting(SettingsManagement.ACTIVE_AI_PROVIDER_KEY, "GEMINI", null));
    }

    @Test
    void preservesExistingSettingsDuringInitialization() {
        when(repository.findByKey(SettingsManagement.ACTIVE_LANGUAGE_ID_KEY))
                .thenReturn(Optional.of(new Setting(SettingsManagement.ACTIVE_LANGUAGE_ID_KEY, "2", null)));
        when(repository.findByKey(SettingsManagement.ACTIVE_AI_PROVIDER_KEY))
                .thenReturn(Optional.of(new Setting(SettingsManagement.ACTIVE_AI_PROVIDER_KEY, "GROQ", null)));

        SettingsManagement initialized = new SettingsManagement(repository,
                new SettingsDefaultsProperties(1, SettingsManagement.ChatProvider.GEMINI));
        initialized.initialize();
        clearInvocations(repository);

        assertEquals(2, initialized.getActiveLanguageId());
        assertEquals(SettingsManagement.ChatProvider.GROQ, initialized.getActiveChatProvider());
        verify(repository, never()).save(any());
    }

    @Test
    void savesSupportedLanguageAndProvider() {
        clearInvocations(repository);
        settings.setActiveLanguageId(1);
        settings.setActiveChatProvider(SettingsManagement.ChatProvider.GEMINI);

        verify(repository).save(new Setting(SettingsManagement.ACTIVE_LANGUAGE_ID_KEY, "1", null));
        verify(repository).save(new Setting(SettingsManagement.ACTIVE_AI_PROVIDER_KEY, "GEMINI", null));
    }

    @Test
    void updatesRuntimeOnlyAfterSuccessfulPersistence() {
        RuntimeSettingsSnapshot before = settings.getRuntimeSettingsSnapshot();

        settings.setActiveLanguageId(2);
        RuntimeSettingsSnapshot after = settings.getRuntimeSettingsSnapshot();

        assertEquals(2, after.activeLanguageId());
        assertEquals(before.activeChatProvider(), after.activeChatProvider());
    }

    @Test
    void persistenceFailureLeavesRuntimeSettingsUnchanged() {
        RuntimeSettingsSnapshot before = settings.getRuntimeSettingsSnapshot();
        doThrow(new IllegalStateException("database unavailable"))
                .when(repository).save(new Setting(SettingsManagement.ACTIVE_LANGUAGE_ID_KEY, "2", null));

        assertThrows(IllegalStateException.class, () -> settings.setActiveLanguageId(2));

        assertSame(before, settings.getRuntimeSettingsSnapshot());
    }

    @Test
    void capturedSnapshotDoesNotChangeAfterSettingsUpdate() {
        RuntimeSettingsSnapshot captured = settings.getRuntimeSettingsSnapshot();

        settings.setActiveChatProvider(SettingsManagement.ChatProvider.GROQ);

        assertEquals(SettingsManagement.ChatProvider.GEMINI, captured.activeChatProvider());
        assertEquals(SettingsManagement.ChatProvider.GROQ, settings.getRuntimeSettingsSnapshot().activeChatProvider());
    }

    @Test
    void rejectsUnsupportedLanguageWithoutSaving() {
        clearInvocations(repository);
        assertThrows(IllegalArgumentException.class, () -> settings.setActiveLanguageId(3));

        verify(repository, never()).save(any());
    }

    @Test
    void rejectsMissingProviderWithoutSaving() {
        clearInvocations(repository);
        assertThrows(IllegalArgumentException.class, () -> settings.setActiveChatProvider(null));

        verify(repository, never()).save(any());
    }

    @Test
    void reportsInvalidPersistedValues() {
        when(repository.findByKey(SettingsManagement.ACTIVE_AI_PROVIDER_KEY))
                .thenReturn(Optional.of(new Setting(SettingsManagement.ACTIVE_AI_PROVIDER_KEY, "OTHER", null)));
        SettingsManagement initialized = new SettingsManagement(repository,
                new SettingsDefaultsProperties(1, SettingsManagement.ChatProvider.GEMINI));

        assertThrows(IllegalStateException.class, initialized::initialize);
    }
}
