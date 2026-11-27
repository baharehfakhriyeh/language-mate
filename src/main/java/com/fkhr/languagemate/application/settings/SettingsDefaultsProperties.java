package com.fkhr.languagemate.application.settings;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "languagemate.settings.defaults")
public record SettingsDefaultsProperties(int activeLanguageId, SettingsManagement.ChatProvider activeAiProvider) {
}
