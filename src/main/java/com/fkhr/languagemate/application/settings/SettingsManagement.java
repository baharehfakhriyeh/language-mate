package com.fkhr.languagemate.application.settings;

import com.fkhr.languagemate.application.settings.model.Setting;
import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;

@Service
@EnableConfigurationProperties(SettingsDefaultsProperties.class)
public class SettingsManagement {

    public static final String ACTIVE_LANGUAGE_ID_KEY = "active_language_id";
    public static final String ACTIVE_AI_PROVIDER_KEY = "active_ai_provider";

    private final SettingsRepository settingsRepository;
    private final SettingsDefaultsProperties defaults;
    private volatile RuntimeSettingsSnapshot runtimeSettings;

    public SettingsManagement(SettingsRepository settingsRepository, SettingsDefaultsProperties defaults) {
        this.settingsRepository = settingsRepository;
        this.defaults = defaults;
    }

    @PostConstruct
    public synchronized void initialize() {
        int activeLanguageId = settingsRepository.findByKey(ACTIVE_LANGUAGE_ID_KEY)
                .map(setting -> parseLanguageId(setting.value()))
                .orElseGet(() -> {
                    save(ACTIVE_LANGUAGE_ID_KEY, Integer.toString(defaults.activeLanguageId()));
                    return defaults.activeLanguageId();
                });
        ChatProvider activeChatProvider = settingsRepository.findByKey(ACTIVE_AI_PROVIDER_KEY)
                .map(setting -> parseChatProvider(setting.value()))
                .orElseGet(() -> {
                    save(ACTIVE_AI_PROVIDER_KEY, defaults.activeAiProvider().name());
                    return defaults.activeAiProvider();
                });
        runtimeSettings = new RuntimeSettingsSnapshot(activeLanguageId, activeChatProvider);
    }

    public int getActiveLanguageId() {
        return getRuntimeSettingsSnapshot().activeLanguageId();
    }

    public ChatProvider getActiveChatProvider() {
        return getRuntimeSettingsSnapshot().activeChatProvider();
    }

    public RuntimeSettingsSnapshot getRuntimeSettingsSnapshot() {
        RuntimeSettingsSnapshot snapshot = runtimeSettings;
        if (snapshot == null) {
            throw new IllegalStateException("Runtime settings have not been initialized");
        }
        return snapshot;
    }

    public synchronized void setActiveLanguageId(int languageId) {
        validateLanguageId(languageId);
        save(ACTIVE_LANGUAGE_ID_KEY, Integer.toString(languageId));
        RuntimeSettingsSnapshot current = getRuntimeSettingsSnapshot();
        runtimeSettings = new RuntimeSettingsSnapshot(languageId, current.activeChatProvider());
    }

    public synchronized void setActiveChatProvider(ChatProvider provider) {
        if (provider == null) {
            throw new IllegalArgumentException("Chat provider must not be null");
        }
        save(ACTIVE_AI_PROVIDER_KEY, provider.name());
        RuntimeSettingsSnapshot current = getRuntimeSettingsSnapshot();
        runtimeSettings = new RuntimeSettingsSnapshot(current.activeLanguageId(), provider);
    }

    private void save(String key, String value) {
        settingsRepository.save(new Setting(key, value, null));
    }

    private int parseLanguageId(String value) {
        try {
            int languageId = Integer.parseInt(value);
            validateLanguageId(languageId);
            return languageId;
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("Stored active language ID is invalid: " + value, exception);
        }
    }

    private void validateLanguageId(int languageId) {
        if (languageId != 1 && languageId != 2) {
            throw new IllegalArgumentException("Unsupported language ID: " + languageId);
        }
    }

    private ChatProvider parseChatProvider(String value) {
        try {
            return ChatProvider.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Stored active chat provider is invalid: " + value, exception);
        }
    }

    public enum ChatProvider {
        GEMINI,
        GROQ
    }
}
