package com.fkhr.languagemate.application.settings.model;

import java.time.Instant;

public record Setting(String key, String value, Instant updatedAt) {
}
