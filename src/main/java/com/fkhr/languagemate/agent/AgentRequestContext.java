package com.fkhr.languagemate.agent;

import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;

import java.util.Objects;

/** Transient request data and the immutable runtime settings captured when processing begins. */
public record AgentRequestContext(String message, RuntimeSettingsSnapshot settings) {

    public AgentRequestContext {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Request message must not be blank.");
        }
        message = message.strip();
        Objects.requireNonNull(settings, "Runtime settings snapshot must not be null");
    }
}
