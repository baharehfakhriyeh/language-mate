package com.fkhr.languagemate.integration.ai.googledrive;

import com.fkhr.languagemate.document.processing.DocumentSource;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;

class GoogleDriveDocumentSourceIntegrationTest extends GoogleDriveIntegrationTest {

    @Autowired
    private DocumentSource documentSource;

    @Autowired
    private GoogleDriveFileSearch fileSearch;

    @Test
    void givenPdfFile_WhenDownload_ThenReturnContent() throws Exception {
        verifyDownload("Artikel_Grammatik_Deutsch.pdf");
    }

    @Test
    void givenDocxFile_WhenDownload_ThenReturnContent() throws Exception {
        verifyDownload("German news.docx");
    }

    @Test
    void givenTxtFile_WhenDownload_ThenReturnContent() throws Exception {
        verifyDownload("ai.txt");
    }

    private void verifyDownload(String fileName) throws Exception {
        String fileId = fileSearch.findByName(fileName).orElseThrow().driveFileId();
        try (InputStream inputStream = documentSource.openStream(fileId)) {
            byte[] content = inputStream.readAllBytes();

            assertThat(content).isNotEmpty();
        }
    }
}

