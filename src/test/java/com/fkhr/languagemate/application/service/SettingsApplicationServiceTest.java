package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;
import com.fkhr.languagemate.application.settings.SettingsManagement;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SettingsApplicationServiceTest {

    @Test
    void givenGermanSettings_whenReading_thenReturnsDocumentedLanguageFields() {
        SettingsManagement settings = mock(SettingsManagement.class);
        when(settings.getRuntimeSettingsSnapshot()).thenReturn(
                new RuntimeSettingsSnapshot(1, SettingsManagement.ChatProvider.GEMINI));
        SettingsApplicationService service = new SettingsApplicationService(settings);

        assertThat(service.getSettings()).isEqualTo(new SettingsApplicationService.SettingsView(
                1, "de", "German", "GEMINI"));
    }

    @Test
    void givenSupportedProvider_whenChanging_thenPersistsAndReturnsUpdatedSettings() {
        SettingsManagement settings = mock(SettingsManagement.class);
        when(settings.getRuntimeSettingsSnapshot()).thenReturn(
                new RuntimeSettingsSnapshot(2, SettingsManagement.ChatProvider.GROQ));
        SettingsApplicationService service = new SettingsApplicationService(settings);

        assertThat(service.changeActiveAiProvider("GROQ")).isEqualTo(new SettingsApplicationService.SettingsView(
                2, "en", "English", "GROQ"));

        verify(settings).setActiveChatProvider(SettingsManagement.ChatProvider.GROQ);
    }

    @Test
    void givenUnsupportedProvider_whenChanging_thenRejectsWithoutUpdatingSettings() {
        SettingsApplicationService service = new SettingsApplicationService(mock(SettingsManagement.class));

        assertThatThrownBy(() -> service.changeActiveAiProvider("OTHER"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Provider must be GEMINI or GROQ.");
    }
}
