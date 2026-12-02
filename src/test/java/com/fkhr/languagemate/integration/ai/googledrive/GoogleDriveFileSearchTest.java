package com.fkhr.languagemate.integration.ai.googledrive;

import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveProperties;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.FileList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
    void shouldFindFileByExactName() throws Exception {
        File file = new File()
                .setId("file-1")
                .setName("German A2.pdf")
                .setMimeType("application/pdf");

        when(listRequest.execute())
                .thenReturn(new FileList().setFiles(List.of(file)));

        Optional<DriveFileMetadata> result =
                fileSearch.findByName("German A2.pdf");

        assertThat(result).isPresent();
        assertThat(result.get().driveFileId()).isEqualTo("file-1");
        assertThat(result.get().name()).isEqualTo("German A2.pdf");

        ArgumentCaptor<String> queryCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(listRequest).setQ(queryCaptor.capture());

        assertThat(queryCaptor.getValue())
                .contains("'folder-123' in parents")
                .contains("trashed = false")
                .contains("name = 'German A2.pdf'")
                .contains("mimeType = 'application/pdf'");

        verify(listRequest).setPageSize(2);
        verify(listRequest).execute();
    }

    @Test
    void shouldReturnEmptyWhenFileDoesNotExist() throws Exception {
        when(listRequest.execute())
                .thenReturn(new FileList().setFiles(List.of()));

        Optional<DriveFileMetadata> result =
                fileSearch.findByName("Unknown.pdf");

        assertThat(result).isEmpty();

        verify(listRequest).execute();
    }

    @Test
    void shouldThrowExceptionWhenDuplicateFilesExist()
            throws Exception {

        File firstFile = new File()
                .setId("file-1")
                .setName("German A2.pdf")
                .setMimeType("application/pdf");

        File secondFile = new File()
                .setId("file-2")
                .setName("German A2.pdf")
                .setMimeType("application/pdf");

        when(listRequest.execute())
                .thenReturn(new FileList()
                        .setFiles(List.of(firstFile, secondFile)));

        assertThatThrownBy(
                () -> fileSearch.findByName("German A2.pdf")
        )
                .isInstanceOf(IOException.class)
                .hasMessageContaining("Multiple files");

        verify(listRequest).execute();
    }

    @Test
    void shouldRejectBlankFileName() {
        assertThatThrownBy(() -> fileSearch.findByName(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("File name must not be blank");

        verifyNoInteractions(drive);
    }

    @Test
    void shouldRejectNullFileName() {
        assertThatThrownBy(() -> fileSearch.findByName(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("File name must not be blank");

        verifyNoInteractions(drive);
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

