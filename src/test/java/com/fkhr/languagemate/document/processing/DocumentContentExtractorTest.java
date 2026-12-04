package com.fkhr.languagemate.document.processing;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentContentExtractorTest {

    @Test
    void givenTextFileWithIrregularWhitespace_whenExtracting_thenReturnsNormalizedTextWithoutPageMetadata()
            throws Exception {
        DocumentContentExtractor extractor = extractor("  Hallo\tWelt  \r\n\r\n\r\nWie geht's?  ".getBytes(StandardCharsets.UTF_8));

        ExtractedDocument result = extractor.extract("lesson.TXT");

        assertThat(result.text()).isEqualTo("Hallo Welt\n\nWie geht's?");
        assertThat(result.pages()).isEmpty();
    }

    @Test
    void givenStableSourceIdAndFileName_whenExtracting_thenOpensByIdAndUsesNameForFormat() {
        DocumentContentExtractor extractor = new DocumentContentExtractor(sourceId -> {
            assertThat(sourceId).isEqualTo("drive-file-42");
            return new ByteArrayInputStream("Hallo".getBytes(StandardCharsets.UTF_8));
        });

        ExtractedDocument result = extractor.extract("drive-file-42", "lesson.txt");

        assertThat(result.text()).isEqualTo("Hallo");
    }

    @Test
    void givenDocxFile_whenExtracting_thenReturnsParagraphTextWithoutPageMetadata()
            throws Exception {
        byte[] content;
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("Guten Morgen");
            document.createParagraph().createRun().setText("Wie geht es dir?");
            document.write(output);
            content = output.toByteArray();
        }
        DocumentContentExtractor extractor = extractor(content);

        ExtractedDocument result = extractor.extract("lesson.docx");

        assertThat(result.text()).contains("Guten Morgen", "Wie geht es dir?");
        assertThat(result.pages()).isEmpty();
    }

    @Test
    void givenPdfWithTextOnMultiplePages_whenExtracting_thenPreservesPageNumbersAndText()
            throws Exception {
        DocumentContentExtractor extractor = extractor(pdf("Seite eins", "Seite zwei"));

        ExtractedDocument result = extractor.extract("lesson.pdf");

        assertThat(result.pages())
                .extracting(ExtractedDocument.PageText::pageNumber)
                .containsExactly(1, 2);
        assertThat(result.pages())
                .extracting(ExtractedDocument.PageText::text)
                .containsExactly("Seite eins", "Seite zwei");
        assertThat(result.text()).isEqualTo("Seite eins\n\nSeite zwei");
    }

    @Test
    void givenUnsupportedExtension_whenExtracting_thenFailsBeforeOpeningSource() {
        DocumentContentExtractor extractor = new DocumentContentExtractor(name -> {
            throw new AssertionError("Unsupported formats must be rejected before opening the source");
        });

        assertThatThrownBy(() -> extractor.extract("lesson.rtf"))
                .isInstanceOf(DocumentProcessingException.class)
                .hasMessageContaining("Unsupported document format");
    }

    @Test
    void givenEmptyOrImageOnlyPdf_whenExtracting_thenReportsThatTextIsUnavailable()
            throws Exception {
        DocumentContentExtractor extractor = extractor(pdf());

        assertThatThrownBy(() -> extractor.extract("empty.pdf"))
                .isInstanceOf(DocumentProcessingException.class)
                .hasMessageContaining("no extractable text");
    }

    @Test
    void givenMalformedDocx_whenExtracting_thenReportsUnreadableDocument() {
        DocumentContentExtractor extractor = extractor("not a docx".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> extractor.extract("broken.docx"))
                .isInstanceOf(DocumentProcessingException.class)
                .hasMessageContaining("Could not read or extract document");
    }

    @Test
    void givenEmptyTextFile_whenExtracting_thenReportsNoExtractableText() {
        DocumentContentExtractor extractor = extractor(new byte[0]);

        assertThatThrownBy(() -> extractor.extract("empty.txt"))
                .isInstanceOf(DocumentProcessingException.class)
                .hasMessageContaining("no extractable text");
    }

    private DocumentContentExtractor extractor(byte[] content) {
        return new DocumentContentExtractor(name -> new ByteArrayInputStream(content));
    }

    private byte[] pdf(String... pageTexts) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            for (String pageText : pageTexts) {
                PDPage page = new PDPage();
                document.addPage(page);
                if (!pageText.isEmpty()) {
                    try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                        stream.beginText();
                        stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                        stream.newLineAtOffset(50, 700);
                        stream.showText(pageText);
                        stream.endText();
                    }
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }
}
