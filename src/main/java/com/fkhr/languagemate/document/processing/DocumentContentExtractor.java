package com.fkhr.languagemate.document.processing;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class DocumentContentExtractor {
    private final DocumentSource documentSource;

    public DocumentContentExtractor(DocumentSource documentSource) {
        this.documentSource = documentSource;
    }

    public ExtractedDocument extract(String sourceName) {
        return extract(sourceName, sourceName);
    }

    /** Extracts the named format from a source addressed by its stable identifier. */
    public ExtractedDocument extract(String sourceId, String sourceName) {
        Format format = Format.from(sourceName);
        try (InputStream input = documentSource.openStream(sourceId)) {
            byte[] content = input.readAllBytes();
            return switch (format) {
                case PDF -> extractPdf(content);
                case DOCX -> extractDocx(content);
                case TXT -> extractText(content);
            };
        } catch (DocumentProcessingException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw new DocumentProcessingException(
                    "Could not read or extract document '" + sourceName + "'. Check that the file is valid and readable.",
                    exception);
        }
    }

    private ExtractedDocument extractPdf(byte[] content) throws IOException {
        List<ExtractedDocument.PageText> pages = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(content)) {
            PDFTextStripper stripper = new PDFTextStripper();
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = normalize(stripper.getText(document));
                pages.add(new ExtractedDocument.PageText(page, pageText));
            }
        }

        String text = pages.stream()
                .map(ExtractedDocument.PageText::text)
                .filter(pageText -> !pageText.isEmpty())
                .reduce((left, right) -> left + "\n\n" + right)
                .orElse("");
        return requireText(new ExtractedDocument(text, pages));
    }

    private ExtractedDocument extractDocx(byte[] content) throws IOException {
        try (XWPFDocument document = new XWPFDocument(new java.io.ByteArrayInputStream(content));
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return requireText(new ExtractedDocument(normalize(extractor.getText()), List.of()));
        }
    }

    private ExtractedDocument extractText(byte[] content) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content))
                    .toString();
            return requireText(new ExtractedDocument(normalize(text), List.of()));
        } catch (CharacterCodingException exception) {
            throw new DocumentProcessingException("Text document is not valid UTF-8.", exception);
        }
    }

    private ExtractedDocument requireText(ExtractedDocument document) {
        if (document.text().isBlank()) {
            throw new DocumentProcessingException(
                    "The document contains no extractable text. Scanned PDFs and image-only documents are not supported.");
        }
        return document;
    }

    private String normalize(String text) {
        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        List<String> normalizedLines = new ArrayList<>();
        boolean previousBlank = true;
        for (String line : lines) {
            String normalizedLine = line.replaceAll("[\\t\\x0B\\f ]+", " ").strip();
            if (normalizedLine.isEmpty()) {
                if (!previousBlank && !normalizedLines.isEmpty()) {
                    normalizedLines.add("");
                }
                previousBlank = true;
            } else {
                normalizedLines.add(normalizedLine);
                previousBlank = false;
            }
        }
        while (!normalizedLines.isEmpty() && normalizedLines.getLast().isEmpty()) {
            normalizedLines.removeLast();
        }
        return String.join("\n", normalizedLines);
    }

    private enum Format {
        PDF(".pdf"),
        DOCX(".docx"),
        TXT(".txt");

        private final String extension;

        Format(String extension) {
            this.extension = extension;
        }

        private static Format from(String sourceName) {
            if (sourceName == null) {
                throw new DocumentProcessingException("A document name with a supported extension is required.");
            }
            String normalizedName = sourceName.toLowerCase(Locale.ROOT);
            for (Format format : values()) {
                if (normalizedName.endsWith(format.extension)) {
                    return format;
                }
            }
            throw new DocumentProcessingException(
                    "Unsupported document format. Supported formats are PDF, DOCX, and TXT.");
        }
    }
}
