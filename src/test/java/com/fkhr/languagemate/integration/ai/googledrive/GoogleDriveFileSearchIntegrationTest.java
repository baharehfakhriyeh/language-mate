package com.fkhr.languagemate.integration.ai.googledrive;

import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
public class GoogleDriveFileSearchIntegrationTest {
    @Autowired
    private GoogleDriveFileSearch fileSearch;

    @Test
    void givenFolder_WhenSearchGoogleDrive_ThenReturnOnlySupportedFilesFromThatFolder() throws IOException {
        var files = fileSearch.search(null);
        assertThat(files)
                .isNotEmpty()
                .allSatisfy(file -> {
                    assertThat(file.driveFileId()).isNotBlank();
                    assertThat(file.name()).isNotBlank();
                    assertThat(file.mimeType()).isIn(
                            "application/pdf",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "text/plain"
                    );
                });
    }

    @Test
    void givenFileName_WhenFilterFiles_ReturnFilteredFileList() throws IOException {
        var files = fileSearch.search("Greman");
        assertThat(files)
                .allSatisfy(file ->
                        assertThat(file.name()).containsIgnoringCase("Greman"));
    }
}
