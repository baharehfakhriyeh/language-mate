package com.fkhr.languagemate.document.processing;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record DocumentScopeSelection(
        DocumentScopeRequest request,
        boolean available,
        String unavailableReason,
        List<ScopedTextSegment> segments) {

    public DocumentScopeSelection {
        segments = List.copyOf(segments);
        if (available && unavailableReason != null) {
            throw new IllegalArgumentException("An available scope cannot have an unavailable reason.");
        }
        if (!available && !segments.isEmpty()) {
            throw new IllegalArgumentException("An unavailable scope cannot contain partial content.");
        }
    }

    public String text() {
        return segments.stream()
                .map(ScopedTextSegment::text)
                .collect(Collectors.joining("\n\n"));
    }

    public Set<Integer> lessonNumbers() {
        return segments.stream()
                .map(ScopedTextSegment::lessonNumber)
                .filter(number -> number != null)
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean wholeDocument() {
        return request.type() == DocumentScopeRequest.Type.WHOLE_DOCUMENT;
    }
}
