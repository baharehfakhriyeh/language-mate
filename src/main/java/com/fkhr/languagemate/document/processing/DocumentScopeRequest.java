package com.fkhr.languagemate.document.processing;

import java.util.Set;
import java.util.TreeSet;

public record DocumentScopeRequest(
        Type type,
        Integer pageStart,
        Integer pageEnd,
        Set<Integer> lessonNumbers) {

    public DocumentScopeRequest {
        if (type == null) {
            throw new IllegalArgumentException("Scope type is required.");
        }
        lessonNumbers = lessonNumbers == null ? Set.of() : Set.copyOf(new TreeSet<>(lessonNumbers));
        switch (type) {
            case WHOLE_DOCUMENT -> {
                if (pageStart != null || pageEnd != null || !lessonNumbers.isEmpty()) {
                    throw new IllegalArgumentException("Whole-document scope cannot include page or lesson filters.");
                }
            }
            case PAGE_RANGE -> {
                if (pageStart == null || pageEnd == null || pageStart < 1 || pageEnd < pageStart || !lessonNumbers.isEmpty()) {
                    throw new IllegalArgumentException("Page range must have positive, ordered bounds and no lesson filter.");
                }
            }
            case LESSONS -> {
                if (pageStart != null || pageEnd != null || lessonNumbers.isEmpty()
                        || lessonNumbers.stream().anyMatch(number -> number == null || number < 1)) {
                    throw new IllegalArgumentException("Lesson scope requires one or more positive lesson numbers only.");
                }
            }
        }
    }

    public static DocumentScopeRequest wholeDocument() {
        return new DocumentScopeRequest(Type.WHOLE_DOCUMENT, null, null, Set.of());
    }

    public static DocumentScopeRequest pageRange(int start, int end) {
        return new DocumentScopeRequest(Type.PAGE_RANGE, start, end, Set.of());
    }

    public static DocumentScopeRequest lessons(Set<Integer> lessonNumbers) {
        return new DocumentScopeRequest(Type.LESSONS, null, null, lessonNumbers);
    }

    public enum Type {
        WHOLE_DOCUMENT,
        PAGE_RANGE,
        LESSONS
    }
}
