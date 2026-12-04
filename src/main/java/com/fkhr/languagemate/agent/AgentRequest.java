package com.fkhr.languagemate.agent;

/** One natural-language input, scoped to a single Agent invocation. */
public record AgentRequest(String message) {
}
