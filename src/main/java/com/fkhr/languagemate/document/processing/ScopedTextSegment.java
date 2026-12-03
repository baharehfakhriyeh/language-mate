package com.fkhr.languagemate.document.processing;

/** A portion of extracted text with only the source metadata that can be established. */
public record ScopedTextSegment(String text, Integer pageNumber, Integer lessonNumber) {
}
