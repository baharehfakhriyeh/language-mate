package com.fkhr.languagemate.integration.ai.googledrive;

import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveProperties;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.FileList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class GoogleDriveFileSearchTest {
    private Drive drive;
    private Drive.Files driveFiles;
    private Drive.Files.List listRequest;
    private GoogleDriveFileSearch fileSearch;

    @BeforeEach
    void setUp() throws IOException {
        drive = mock(Drive.class);
        driveFiles = mock(Drive.Files.class);
        listRequest = mock(Drive.Files.List.class);

        GoogleDriveProperties properties = mock(
                GoogleDriveProperties.class
        );

        when(properties.folderId()).thenReturn("folder-123");
        when(drive.files()).thenReturn(driveFiles);
        when(driveFiles.list()).thenReturn(listRequest);

        when(listRequest.setQ(anyString())).thenReturn(listRequest);
        when(listRequest.setFields(anyString())).thenReturn(listRequest);
        when(listRequest.setPageSize(anyInt())).thenReturn(listRequest);
        when(listRequest.setPageToken(any())).thenReturn(listRequest);

        fileSearch = new GoogleDriveFileSearch(drive, properties);
    }

    @Test
    void shouldRetrieveAllPages() throws Exception {

        File firstFile = new File()
                .setId("file-1")
                .setName("German A1.pdf")
                .setMimeType("application/pdf");

        File secondFile = new File()
                .setId("file-2")
                .setName("German A2.pdf")
                .setMimeType("application/pdf");

        FileList firstPage = new FileList()
                .setFiles(List.of(firstFile))
                .setNextPageToken("next-page");

        FileList secondPage = new FileList()
                .setFiles(List.of(secondFile));

        when(listRequest.execute())
                .thenReturn(firstPage, secondPage);

        List<DriveFileMetadata> result = fileSearch.search(null);

        assertThat(result)
                .hasSize(2)
                .extracting(DriveFileMetadata::driveFileId)
                .containsExactly("file-1", "file-2");

        verify(listRequest, times(2)).execute();

        verify(listRequest).setPageToken(null);
        verify(listRequest).setPageToken("next-page");
    }
}

