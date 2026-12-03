package com.fkhr.languagemate.document.processing;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class DocumentChunker {
    /** Maximum target content size per chunk, measured in UTF-16 characters. */
    public static final int TARGET_CHUNK_SIZE_CHARS = 2_500;

    /** Maximum overlap carried between chunks within the same page/lesson segment. */
    public static final int OVERLAP_CHARS = 250;

    private static final int MIN_PREFERRED_BOUNDARY_DISTANCE = TARGET_CHUNK_SIZE_CHARS / 2;

    public List<PreparedDocumentChunk> chunk(DocumentScopeSelection selection) {
        if (selection == null) {
            throw new IllegalArgumentException("A document scope selection is required.");
        }
        if (!selection.available()) {
            throw new DocumentProcessingException(
                    "Cannot chunk an unavailable document scope: " + selection.unavailableReason());
        }

        List<PreparedDocumentChunk> chunks = new ArrayList<>();
        for (ScopedTextSegment segment : selection.segments()) {
            if (segment.text() == null || segment.text().isBlank()) {
                continue;
            }
            appendChunks(segment, chunks);
        }
        if (chunks.isEmpty()) {
            throw new DocumentProcessingException("The selected document scope contains no text to chunk.");
        }
        return List.copyOf(chunks);
    }

    private void appendChunks(ScopedTextSegment segment, List<PreparedDocumentChunk> chunks) {
        String text = segment.text();
        int start = 0;
        List<Integer> lessons = segment.lessonNumber() == null ? null : List.of(segment.lessonNumber());

        while (start < text.length()) {
            int end = chooseChunkEnd(text, start);
            String content = text.substring(start, end).strip();
            if (!content.isEmpty()) {
                chunks.add(new PreparedDocumentChunk(chunks.size(), content, segment.pageNumber(), lessons));
            }
            if (end == text.length()) {
                break;
            }

            int nextStart = chooseNextStart(text, start, end);
            if (nextStart <= start || nextStart >= text.length()) {
                start = end;
            } else {
                start = nextStart;
            }
        }
    }

    private int chooseChunkEnd(String text, int start) {
        int targetEnd = Math.min(start + TARGET_CHUNK_SIZE_CHARS, text.length());
        if (targetEnd == text.length()) {
            return targetEnd;
        }

        int paragraphBoundary = lastParagraphBoundary(text, start, targetEnd);
        int sentenceBoundary = lastSentenceBoundary(text, start, targetEnd);
        int wordBoundary = lastWordBoundary(text, start, targetEnd);
        int preferredMinimum = start + MIN_PREFERRED_BOUNDARY_DISTANCE;

        if (paragraphBoundary >= preferredMinimum) {
            return paragraphBoundary;
        }
        if (sentenceBoundary >= preferredMinimum) {
            return sentenceBoundary;
        }
        if (wordBoundary > start) {
            return wordBoundary;
        }
        if (sentenceBoundary > start) {
            return sentenceBoundary;
        }
        if (paragraphBoundary > start) {
            return paragraphBoundary;
        }

        // Keep an overlong, indivisible word intact rather than cutting through it.
        int nextWordBoundary = nextWordBoundary(text, targetEnd);
        return nextWordBoundary > start ? nextWordBoundary : text.length();
    }

    private int lastParagraphBoundary(String text, int start, int targetEnd) {
        int boundary = -1;
        int position = text.indexOf("\n\n", start);
        while (position >= 0 && position + 2 <= targetEnd) {
            boundary = position + 2;
            position = text.indexOf("\n\n", position + 2);
        }
        return boundary;
    }

    private int lastSentenceBoundary(String text, int start, int targetEnd) {
        int boundary = -1;
        for (int position = start; position < targetEnd; position++) {
            char current = text.charAt(position);
            if ((current == '.' || current == '!' || current == '?')
                    && (position + 1 == text.length() || Character.isWhitespace(text.charAt(position + 1)))
                    && !isDecimalPoint(text, position)) {
                boundary = position + 1;
            }
        }
        return boundary;
    }

    private boolean isDecimalPoint(String text, int position) {
        return position > 0 && position + 1 < text.length()
                && Character.isDigit(text.charAt(position - 1))
                && Character.isDigit(text.charAt(position + 1));
    }

    private int lastWordBoundary(String text, int start, int targetEnd) {
        for (int position = targetEnd - 1; position > start; position--) {
            if (Character.isWhitespace(text.charAt(position))) {
                return position + 1;
            }
        }
        return -1;
    }

    private int nextWordBoundary(String text, int start) {
        for (int position = start; position < text.length(); position++) {
            if (Character.isWhitespace(text.charAt(position))) {
                return position;
            }
        }
        return -1;
    }

    private int chooseNextStart(String text, int previousStart, int previousEnd) {
        int desiredStart = Math.max(previousStart + 1, previousEnd - OVERLAP_CHARS);
        for (int position = desiredStart; position < previousEnd; position++) {
            if (Character.isWhitespace(text.charAt(position))) {
                return position + 1;
            }
        }
        // Avoid splitting a long word to create an overlap; the next chunk starts after it.
        return previousEnd;
    }
}
