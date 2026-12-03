package com.fkhr.languagemate.document.processing;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class DocumentScopeSelector {
    private static final Pattern LESSON_HEADING = Pattern.compile(
            "^\\s*(?:lektion|lesson|unit|einheit)\\s+(\\d+)\\b.*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public DocumentScopeSelection select(ExtractedDocument document, DocumentScopeRequest request) {
        if (document == null || request == null) {
            throw new IllegalArgumentException("Extracted document and scope request are required.");
        }

        List<ScopedTextSegment> identifiedSegments = identifyLessons(document);
        if (identifiedSegments.isEmpty()) {
            return unavailable(request, "The document contains no text for the requested scope.");
        }

        return switch (request.type()) {
            case WHOLE_DOCUMENT -> available(request, identifiedSegments);
            case PAGE_RANGE -> selectPages(document, request, identifiedSegments);
            case LESSONS -> selectLessons(request, identifiedSegments);
        };
    }

    private List<ScopedTextSegment> identifyLessons(ExtractedDocument document) {
        List<ScopedTextSegment> segments = new ArrayList<>();
        Integer[] activeLesson = {null};
        if (document.pages().isEmpty()) {
            appendLessonSegments(document.text(), null, activeLesson, segments);
        } else {
            for (ExtractedDocument.PageText page : document.pages()) {
                appendLessonSegments(page.text(), page.pageNumber(), activeLesson, segments);
            }
        }
        return segments;
    }

    private void appendLessonSegments(
            String pageText,
            Integer pageNumber,
            Integer[] activeLesson,
            List<ScopedTextSegment> segments) {
        StringBuilder segmentText = new StringBuilder();
        Integer segmentLesson = activeLesson[0];
        for (String line : pageText.split("\\R", -1)) {
            Matcher heading = LESSON_HEADING.matcher(line);
            if (heading.matches()) {
                flushSegment(segments, segmentText, pageNumber, segmentLesson);
                activeLesson[0] = Integer.parseInt(heading.group(1));
                segmentLesson = activeLesson[0];
            }
            if (line.isBlank()) {
                if (!segmentText.isEmpty() && !segmentText.toString().endsWith("\n\n")) {
                    if (segmentText.charAt(segmentText.length() - 1) != '\n') {
                        segmentText.append('\n');
                    }
                    segmentText.append('\n');
                }
            } else {
                if (!segmentText.isEmpty() && segmentText.charAt(segmentText.length() - 1) != '\n') {
                    segmentText.append('\n');
                }
                segmentText.append(line.strip());
            }
        }
        flushSegment(segments, segmentText, pageNumber, segmentLesson);
    }

    private void flushSegment(
            List<ScopedTextSegment> segments,
            StringBuilder text,
            Integer pageNumber,
            Integer lessonNumber) {
        if (!text.isEmpty()) {
            segments.add(new ScopedTextSegment(text.toString(), pageNumber, lessonNumber));
            text.setLength(0);
        }
    }

    private DocumentScopeSelection selectPages(
            ExtractedDocument document,
            DocumentScopeRequest request,
            List<ScopedTextSegment> segments) {
        if (document.pages().isEmpty()) {
            return unavailable(request, "Page information is unavailable for this document.");
        }

        Set<Integer> availablePages = new HashSet<>();
        document.pages().forEach(page -> availablePages.add(page.pageNumber()));
        List<Integer> missingPages = new ArrayList<>();
        for (int page = request.pageStart(); page <= request.pageEnd(); page++) {
            if (!availablePages.contains(page)) {
                missingPages.add(page);
            }
        }
        if (!missingPages.isEmpty()) {
            return unavailable(request, "Page information is unavailable for requested page(s): " + missingPages + ".");
        }

        List<ScopedTextSegment> selected = segments.stream()
                .filter(segment -> segment.pageNumber() >= request.pageStart()
                        && segment.pageNumber() <= request.pageEnd())
                .toList();
        return selected.isEmpty()
                ? unavailable(request, "The requested page range contains no extractable text.")
                : available(request, selected);
    }

    private DocumentScopeSelection selectLessons(
            DocumentScopeRequest request,
            List<ScopedTextSegment> segments) {
        List<ScopedTextSegment> selected = segments.stream()
                .filter(segment -> segment.lessonNumber() != null
                        && request.lessonNumbers().contains(segment.lessonNumber()))
                .toList();
        Set<Integer> foundLessons = new TreeSet<>();
        selected.forEach(segment -> foundLessons.add(segment.lessonNumber()));
        Set<Integer> missingLessons = new TreeSet<>(request.lessonNumbers());
        missingLessons.removeAll(foundLessons);
        if (!missingLessons.isEmpty()) {
            return unavailable(request, "Could not identify requested lesson number(s): " + missingLessons + ".");
        }
        return available(request, selected);
    }

    private DocumentScopeSelection available(DocumentScopeRequest request, List<ScopedTextSegment> segments) {
        return new DocumentScopeSelection(request, true, null, segments);
    }

    private DocumentScopeSelection unavailable(DocumentScopeRequest request, String reason) {
        return new DocumentScopeSelection(request, false, reason, List.of());
    }
}
