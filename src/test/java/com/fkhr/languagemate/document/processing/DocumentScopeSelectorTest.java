package com.fkhr.languagemate.document.processing;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentScopeSelectorTest {
    private final DocumentScopeSelector selector = new DocumentScopeSelector();

    @Test
    void givenWholeDocument_whenSelecting_thenReturnsAllTextAndKnownNumericLessonNumbers() {
        ExtractedDocument document = new ExtractedDocument(
                "Preface\nLektion 1: Hallo\nText eins\nLesson 2 - Hello\nText two", List.of());

        DocumentScopeSelection result = selector.select(document, DocumentScopeRequest.wholeDocument());

        assertThat(result.available()).isTrue();
        assertThat(result.wholeDocument()).isTrue();
        assertThat(result.text()).contains("Preface", "Lektion 1: Hallo", "Lesson 2 - Hello");
        assertThat(result.lessonNumbers()).containsExactlyInAnyOrder(1, 2);
        assertThat(result.segments()).filteredOn(segment -> segment.text().equals("Preface"))
                .singleElement().extracting(ScopedTextSegment::lessonNumber).isNull();
    }

    @Test
    void givenPageRange_whenSelecting_thenReturnsOnlyRequestedPagesAndPageNumbers() {
        ExtractedDocument document = new ExtractedDocument(
                "ignored", List.of(
                new ExtractedDocument.PageText(1, "Page one"),
                new ExtractedDocument.PageText(2, "Page two"),
                new ExtractedDocument.PageText(3, "Page three")));

        DocumentScopeSelection result = selector.select(document, DocumentScopeRequest.pageRange(2, 3));

        assertThat(result.available()).isTrue();
        assertThat(result.text()).isEqualTo("Page two\n\nPage three");
        assertThat(result.segments()).extracting(ScopedTextSegment::pageNumber).containsExactly(2, 3);
    }

    @Test
    void givenPageRangeWithoutPageMetadata_whenSelecting_thenReportsUnavailableWithoutFallback() {
        ExtractedDocument document = new ExtractedDocument("All the text", List.of());

        DocumentScopeSelection result = selector.select(document, DocumentScopeRequest.pageRange(1, 2));

        assertThat(result.available()).isFalse();
        assertThat(result.unavailableReason()).contains("Page information is unavailable");
        assertThat(result.segments()).isEmpty();
    }

    @Test
    void givenMissingPageNumber_whenSelectingRange_thenReportsUnavailableWithoutReturningPartialText() {
        ExtractedDocument document = new ExtractedDocument(
                "ignored", List.of(new ExtractedDocument.PageText(1, "Page one")));

        DocumentScopeSelection result = selector.select(document, DocumentScopeRequest.pageRange(1, 2));

        assertThat(result.available()).isFalse();
        assertThat(result.unavailableReason()).contains("2");
        assertThat(result.segments()).isEmpty();
    }

    @Test
    void givenRecognizedLessonLabels_whenSelectingLessons_thenKeepsOnlyTheirNumericValuesAndContent() {
        ExtractedDocument document = new ExtractedDocument(
                "Einführung\nLektion 1: Hallo\nText eins\nEinheit 2\nText zwei\nUnit 3 - Third\nText drei",
                List.of());

        DocumentScopeSelection result = selector.select(document, DocumentScopeRequest.lessons(Set.of(1, 3)));

        assertThat(result.available()).isTrue();
        assertThat(result.text()).contains("Lektion 1: Hallo", "Unit 3 - Third")
                .doesNotContain("Text zwei", "Einheit 2");
        assertThat(result.lessonNumbers()).containsExactlyInAnyOrder(1, 3);
    }

    @Test
    void givenUnknownLessonHeading_whenSelectingLessons_thenDoesNotGuessTheLessonNumber() {
        ExtractedDocument document = new ExtractedDocument("Kapitel I\nText", List.of());

        DocumentScopeSelection result = selector.select(document, DocumentScopeRequest.lessons(Set.of(1)));

        assertThat(result.available()).isFalse();
        assertThat(result.unavailableReason()).contains("lesson number(s): [1]");
        assertThat(result.segments()).isEmpty();
    }

    @Test
    void givenSeveralRequestedLessonsWithOneMissing_whenSelecting_thenReturnsUnavailableInsteadOfPartialContent() {
        ExtractedDocument document = new ExtractedDocument("Lektion 1\nText eins", List.of());

        DocumentScopeSelection result = selector.select(document, DocumentScopeRequest.lessons(Set.of(1, 2)));

        assertThat(result.available()).isFalse();
        assertThat(result.unavailableReason()).contains("[2]");
        assertThat(result.segments()).isEmpty();
    }

    @Test
    void givenInvalidPageRange_whenCreatingRequest_thenRejectsInvalidBounds() {
        assertThatThrownBy(() -> DocumentScopeRequest.pageRange(3, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("positive, ordered bounds");
    }
}
