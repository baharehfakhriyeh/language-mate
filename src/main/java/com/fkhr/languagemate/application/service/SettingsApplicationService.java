package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;
import com.fkhr.languagemate.application.settings.SettingsManagement;
import org.springframework.stereotype.Service;

import java.util.Objects;

/** Exposes settings operations as application use cases. */
@Service
public class SettingsApplicationService {

    private final SettingsManagement settingsManagement;

    public SettingsApplicationService(SettingsManagement settingsManagement) {
        this.settingsManagement = Objects.requireNonNull(settingsManagement);
    }

    public SettingsView getSettings() {
        return view(settingsManagement.getRuntimeSettingsSnapshot());
    }

    public SettingsView changeActiveLanguage(int languageId) {
        settingsManagement.setActiveLanguageId(languageId);
        return getSettings();
    }

    public SettingsView changeActiveAiProvider(String provider) {
        if (provider == null || provider.isBlank()) {
            throw new IllegalArgumentException("Provider must be GEMINI or GROQ.");
        }
        SettingsManagement.ChatProvider parsedProvider;
        try {
            parsedProvider = SettingsManagement.ChatProvider.valueOf(provider);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Provider must be GEMINI or GROQ.");
        }
        settingsManagement.setActiveChatProvider(parsedProvider);
        return getSettings();
    }

    private SettingsView view(RuntimeSettingsSnapshot snapshot) {
        return switch (snapshot.activeLanguageId()) {
            case 1 -> new SettingsView(1, "de", "German", snapshot.activeChatProvider().name());
            case 2 -> new SettingsView(2, "en", "English", snapshot.activeChatProvider().name());
            default -> throw new IllegalStateException("Unsupported active language setting.");
        };
    }

    public record SettingsView(
            int activeLanguageId,
            String activeLanguageCode,
            String activeLanguageName,
            String activeAiProvider) {
    }
}
