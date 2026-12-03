package com.fkhr.languagemate.document.processing;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentChunkerTest {
    private final DocumentChunker chunker = new DocumentChunker();

    @Test
    void givenShortPages_whenChunking_thenReturnsOneOrderedChunkPerPage() {
        DocumentScopeSelection selection = selection(
                segment("Page one text", 1, 1),
                segment("Page two text", 2, 1));

        List<PreparedDocumentChunk> chunks = chunker.chunk(selection);

        assertThat(chunks).extracting(PreparedDocumentChunk::chunkIndex).containsExactly(0, 1);
        assertThat(chunks).extracting(PreparedDocumentChunk::content)
                .containsExactly("Page one text", "Page two text");
        assertThat(chunks).extracting(PreparedDocumentChunk::pageNumber).containsExactly(1, 2);
    }

    @Test
    void givenLongParagraph_whenChunking_thenSplitsBelowTargetAtSentenceOrWordBoundaries() {
        String paragraph = ("Dieser Satz endet hier. ").repeat(180);

        List<PreparedDocumentChunk> chunks = chunker.chunk(selection(segment(paragraph, 1, 2)));

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks).allSatisfy(chunk ->
                assertThat(chunk.content().length()).isLessThanOrEqualTo(DocumentChunker.TARGET_CHUNK_SIZE_CHARS));
        assertThat(chunks).allSatisfy(chunk ->
                assertThat(chunk.content()).doesNotStartWith(" ").doesNotEndWith(" "));
        assertThat(chunks).extracting(PreparedDocumentChunk::chunkIndex)
                .containsExactlyElementsOf(java.util.stream.IntStream.range(0, chunks.size()).boxed().toList());
    }

    @Test
    void givenLongParagraphWithoutSentencePunctuation_whenChunking_thenSplitsOnlyBetweenWords() {
        String paragraph = java.util.stream.IntStream.range(0, 600)
                .mapToObj(index -> "Wort" + index)
                .collect(java.util.stream.Collectors.joining(" "));

        List<PreparedDocumentChunk> chunks = chunker.chunk(selection(segment(paragraph, 1, 1)));

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk.content().length()).isLessThanOrEqualTo(DocumentChunker.TARGET_CHUNK_SIZE_CHARS);
            assertThat(chunk.content()).matches("Wort\\d+( Wort\\d+)*");
        });
    }

    @Test
    void givenLongSegment_whenChunking_thenCarriesOverlapFromTheSameSegment() {
        String paragraph = "Wortfolge endet hier. ".repeat(300);

        List<PreparedDocumentChunk> chunks = chunker.chunk(selection(segment(paragraph, 1, 1)));

        assertThat(chunks).hasSizeGreaterThan(1);
        String nextChunkPrefix = chunks.get(1).content().substring(0, 50);
        int overlapPosition = chunks.get(0).content().lastIndexOf(nextChunkPrefix);
        assertThat(overlapPosition)
                .isGreaterThanOrEqualTo(chunks.get(0).content().length() - DocumentChunker.OVERLAP_CHARS - 60);
        assertThat(chunks.get(0).content().substring(overlapPosition).length())
                .isLessThanOrEqualTo(DocumentChunker.OVERLAP_CHARS + 60);
    }

    @Test
    void givenUnbrokenWordLongerThanTarget_whenChunking_thenKeepsIndivisibleWordIntact() {
        String indivisibleWord = "x".repeat(DocumentChunker.TARGET_CHUNK_SIZE_CHARS + 10);

        List<PreparedDocumentChunk> chunks = chunker.chunk(selection(segment(indivisibleWord, 1, null)));

        assertThat(chunks).singleElement()
                .satisfies(chunk -> assertThat(chunk.content()).isEqualTo(indivisibleWord));
    }

    @Test
    void givenLessonSpanningMultiplePages_whenChunking_thenKeepsPageBoundaryAndLessonMetadata() {
        DocumentScopeSelection selection = selection(
                segment("Lektion 2\nSeite eins", 4, 2),
                segment("Fortsetzung auf Seite zwei", 5, 2));

        List<PreparedDocumentChunk> chunks = chunker.chunk(selection);

        assertThat(chunks).extracting(PreparedDocumentChunk::content)
                .containsExactly("Lektion 2\nSeite eins", "Fortsetzung auf Seite zwei");
        assertThat(chunks).extracting(PreparedDocumentChunk::pageNumber).containsExactly(4, 5);
        assertThat(chunks).extracting(PreparedDocumentChunk::lessonNumbers)
                .containsExactly(List.of(2), List.of(2));
    }

    @Test
    void givenUnknownPageAndLessonMetadata_whenChunking_thenLeavesMetadataUnknown() {
        List<PreparedDocumentChunk> chunks = chunker.chunk(selection(segment("Unassigned text", null, null)));

        assertThat(chunks).singleElement().satisfies(chunk -> {
            assertThat(chunk.pageNumber()).isNull();
            assertThat(chunk.lessonNumbers()).isNull();
        });
    }

    @Test
    void givenLongSegmentAndAdjacentPageSegments_whenChunking_thenOverlapDoesNotCrossSegmentBoundary() {
        String firstPage = "Alpha sentence. ".repeat(220);
        String secondPage = "BETA page starts here.";

        List<PreparedDocumentChunk> chunks = chunker.chunk(selection(
                segment(firstPage, 1, 1),
                segment(secondPage, 2, 1)));

        assertThat(chunks).hasSizeGreaterThan(2);
        PreparedDocumentChunk lastFirstPageChunk = chunks.stream()
                .filter(chunk -> chunk.pageNumber() == 1)
                .reduce((left, right) -> right)
                .orElseThrow();
        PreparedDocumentChunk firstSecondPageChunk = chunks.stream()
                .filter(chunk -> chunk.pageNumber() == 2)
                .findFirst()
                .orElseThrow();
        assertThat(firstSecondPageChunk.content()).isEqualTo(secondPage);
        assertThat(lastFirstPageChunk.content()).doesNotContain("BETA");
        assertThat(chunks).extracting(PreparedDocumentChunk::chunkIndex)
                .containsExactlyElementsOf(java.util.stream.IntStream.range(0, chunks.size()).boxed().toList());
    }

    @Test
    void givenAdjacentLessonSegmentsOnSamePage_whenChunking_thenOverlapDoesNotCrossLessonBoundary() {
        String firstLesson = "Erste Lektion endet hier. ".repeat(180);
        String secondLesson = "Zweite Lektion beginnt hier.";

        List<PreparedDocumentChunk> chunks = chunker.chunk(selection(
                segment(firstLesson, 1, 1),
                segment(secondLesson, 1, 2)));

        PreparedDocumentChunk secondLessonChunk = chunks.stream()
                .filter(chunk -> chunk.lessonNumbers().equals(List.of(2)))
                .findFirst()
                .orElseThrow();
        assertThat(secondLessonChunk.content()).isEqualTo(secondLesson);
        assertThat(secondLessonChunk.content()).doesNotContain("Erste Lektion");
        assertThat(chunks).extracting(PreparedDocumentChunk::chunkIndex)
                .containsExactlyElementsOf(java.util.stream.IntStream.range(0, chunks.size()).boxed().toList());
    }

    @Test
    void givenScopeSelectionWithParagraphBreaks_whenChunking_thenPreservesParagraphSeparation() {
        DocumentScopeSelector selector = new DocumentScopeSelector();
        ExtractedDocument document = new ExtractedDocument("Absatz eins\n\nAbsatz zwei", List.of());
        DocumentScopeSelection selection = selector.select(document, DocumentScopeRequest.wholeDocument());

        List<PreparedDocumentChunk> chunks = chunker.chunk(selection);

        assertThat(chunks).singleElement()
                .extracting(PreparedDocumentChunk::content)
                .isEqualTo("Absatz eins\n\nAbsatz zwei");
    }

    @Test
    void givenEmptyScope_whenChunking_thenReturnsClearProcessingError() {
        DocumentScopeSelection selection = selection(segment(" \n\t ", null, null));

        assertThatThrownBy(() -> chunker.chunk(selection))
                .isInstanceOf(DocumentProcessingException.class)
                .hasMessageContaining("contains no text to chunk");
    }

    @Test
    void givenUnavailableScope_whenChunking_thenPropagatesUnavailableReason() {
        DocumentScopeSelection selection = new DocumentScopeSelection(
                DocumentScopeRequest.pageRange(1, 2), false, "Page information is unavailable.", List.of());

        assertThatThrownBy(() -> chunker.chunk(selection))
                .isInstanceOf(DocumentProcessingException.class)
                .hasMessageContaining("Page information is unavailable");
    }

    private DocumentScopeSelection selection(ScopedTextSegment... segments) {
        return new DocumentScopeSelection(
                DocumentScopeRequest.wholeDocument(), true, null, List.of(segments));
    }

    private ScopedTextSegment segment(String content, Integer page, Integer lesson) {
        return new ScopedTextSegment(content, page, lesson);
    }
}
