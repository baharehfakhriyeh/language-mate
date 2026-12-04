package com.fkhr.languagemate.agent;

/** Application-level result of one Agent request. */
public enum AgentOutcome {
    COMPLETED,
    AWAITING_APPROVAL,
    NEEDS_CLARIFICATION,
    FAILED
}
