package com.fkhr.languagemate.integration.ai.googledrive;


import com.fkhr.languagemate.document.processing.DocumentSource;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveDocumentSource;
import com.google.api.services.drive.Drive;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class GoogleDriveDocumentSourceTest {

    private Drive drive;
    private Drive.Files driveFiles;
    private Drive.Files.Get getRequest;
    private DocumentSource documentSource;

    @BeforeEach
    void setUp() {
        drive = mock(Drive.class);
        driveFiles = mock(Drive.Files.class);
        getRequest = mock(Drive.Files.Get.class);
        when(drive.files()).thenReturn(driveFiles);
        documentSource = new GoogleDriveDocumentSource(drive);
    }

    @Test
    void givenDriveFileId_whenDownloading_thenFetchesThatFileDirectly()
            throws Exception {
        InputStream expectedStream =
                new ByteArrayInputStream("document content".getBytes());
        when(driveFiles.get("file-123")).thenReturn(getRequest);

        when(getRequest.executeMediaAsInputStream())
                .thenReturn(expectedStream);

        InputStream result = documentSource.openStream("file-123");

        assertThat(result).isSameAs(expectedStream);

        verify(driveFiles).get("file-123");
        verify(getRequest).executeMediaAsInputStream();
    }

    @Test
    void givenBlankId_whenOpening_thenRejectsWithoutDriveCall() {
        assertThatThrownBy(() -> documentSource.openStream(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("file ID");
        verifyNoInteractions(drive);
    }
}
