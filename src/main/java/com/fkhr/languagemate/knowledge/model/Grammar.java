package com.fkhr.languagemate.knowledge.model;

import java.time.Instant;

public record Grammar(
        Long id,
        int languageId,
        Long analysisId,
        String title,
        String normalizedTitle,
        String explanation,
        Instant createdAt,
        Instant updatedAt) {
}
