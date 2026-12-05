package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentMetadataApplicationServiceTest {

    @Test
    void givenSearchQuery_whenSearching_thenReturnsDriveMetadata() throws IOException {
        GoogleDriveFileSearch fileSearch = mock(GoogleDriveFileSearch.class);
        DriveFileMetadata metadata = new DriveFileMetadata("file-1", "Book.pdf", "application/pdf", null, 200L);
        when(fileSearch.search("Book")).thenReturn(List.of(metadata));
        DocumentMetadataApplicationService service = new DocumentMetadataApplicationService(fileSearch);

        assertThat(service.search("Book")).containsExactly(metadata);

        verify(fileSearch).search("Book");
    }

    @Test
    void givenBlankQuery_whenSearching_thenRejectsInput() {
        DocumentMetadataApplicationService service = new DocumentMetadataApplicationService(
                mock(GoogleDriveFileSearch.class));

        assertThatThrownBy(() -> service.search(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
