package com.fkhr.languagemate.document.management.model;

import java.time.Instant;
import java.util.List;

public record DocumentAnalysis(
        Long id,
        long documentId,
        Integer pageStart,
        Integer pageEnd,
        List<Integer> lessonNumbers,
        boolean wholeDocument,
        Instant createdAt) {
}
