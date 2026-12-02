package com.fkhr.languagemate.integration.ai.googledrive;

import com.fkhr.languagemate.document.processing.DocumentSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class GoogleDriveDocumentSourceIntegrationTest {

    @Autowired
    private DocumentSource documentSource;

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
        try (InputStream inputStream = documentSource.openStream(fileName)) {
            byte[] content = inputStream.readAllBytes();

            assertThat(content).isNotEmpty();
        }
    }
}

