package com.fkhr.languagemate.document.processing;

import java.util.List;

/**
 * Extracted document text and page locations when the source format exposes them.
 */
public record ExtractedDocument(String text, List<PageText> pages) {
    public ExtractedDocument {
        pages = List.copyOf(pages);
    }

    public record PageText(int pageNumber, String text) {
    }
}
