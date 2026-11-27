package com.fkhr.languagemate.application.settings;

public record RuntimeSettingsSnapshot(int activeLanguageId, SettingsManagement.ChatProvider activeChatProvider) {
}
