package com.fkhr.languagemate.knowledge.model;

import java.time.Instant;
import java.util.List;

public record Vocabulary(
        Long id,
        int languageId,
        long wordTypeId,
        Long analysisId,
        String word,
        String normalizedWord,
        String article,
        String pluralForm,
        List<String> translations,
        List<String> examples,
        Instant createdAt,
        Instant updatedAt) {
}
