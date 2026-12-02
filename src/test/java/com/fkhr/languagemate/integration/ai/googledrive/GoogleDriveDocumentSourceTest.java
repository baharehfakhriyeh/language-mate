package com.fkhr.languagemate.integration.ai.googledrive;


import com.fkhr.languagemate.document.processing.DocumentSource;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveDocumentSource;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import com.google.api.services.drive.Drive;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class GoogleDriveDocumentSourceTest {

    private Drive drive;
    private Drive.Files driveFiles;
    private Drive.Files.Get getRequest;
    private GoogleDriveFileSearch fileSearch;
    private DocumentSource documentSource;

    @BeforeEach
    void setUp() {
        drive = mock(Drive.class);
        driveFiles = mock(Drive.Files.class);
        getRequest = mock(Drive.Files.Get.class);
        fileSearch = mock(GoogleDriveFileSearch.class);

        when(drive.files()).thenReturn(driveFiles);

        documentSource = new GoogleDriveDocumentSource(
                drive,
                fileSearch
        );
    }

    @Test
    void shouldDownloadFileWhenItExistsInConfiguredFolder()
            throws Exception {

        DriveFileMetadata metadata = new DriveFileMetadata(
                "file-123",
                "German A2.pdf",
                "application/pdf",
                "https://drive.google.com/file/d/file-123",
                1024L
        );

        InputStream expectedStream =
                new ByteArrayInputStream("document content".getBytes());

        when(fileSearch.findByName("German A2.pdf"))
                .thenReturn(Optional.of(metadata));

        when(driveFiles.get("file-123")).thenReturn(getRequest);

        when(getRequest.executeMediaAsInputStream())
                .thenReturn(expectedStream);

        InputStream result =
                documentSource.openStream("German A2.pdf");

        assertThat(result).isSameAs(expectedStream);

        verify(fileSearch).findByName("German A2.pdf");
        verify(driveFiles).get("file-123");
        verify(getRequest).executeMediaAsInputStream();
    }

    @Test
    void shouldThrowExceptionWhenFileDoesNotExist()
            throws Exception {

        when(fileSearch.findByName("Unknown.pdf"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> documentSource.openStream("Unknown.pdf")
        )
                .isInstanceOf(FileNotFoundException.class);

        verify(fileSearch).findByName("Unknown.pdf");
        verifyNoInteractions(drive);
    }

    @Test
    void shouldNotDownloadFileWhenSearchFails()
            throws Exception {

        when(fileSearch.findByName("German A2.pdf"))
                .thenThrow(new java.io.IOException("Drive search failed"));

        assertThatThrownBy(
                () -> documentSource.openStream("German A2.pdf")
        )
                .isInstanceOf(java.io.IOException.class)
                .hasMessage("Drive search failed");

        verifyNoInteractions(drive);
    }
}
