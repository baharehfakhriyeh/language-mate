package com.fkhr.languagemate.document.processing;

import java.util.List;

/** A chunk ready for later analysis, with no embedding or persistence data. */
public record PreparedDocumentChunk(
        int chunkIndex,
        String content,
        Integer pageNumber,
        List<Integer> lessonNumbers) {

    public PreparedDocumentChunk {
        lessonNumbers = lessonNumbers == null ? null : List.copyOf(lessonNumbers);
    }
}
