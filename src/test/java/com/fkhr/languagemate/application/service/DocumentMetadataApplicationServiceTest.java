package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentMetadataApplicationServiceTest {

    @Test
    void givenExactFilename_whenLookingUp_thenReturnsMatchingDriveMetadata() throws IOException {
        GoogleDriveFileSearch fileSearch = mock(GoogleDriveFileSearch.class);
        DriveFileMetadata metadata = new DriveFileMetadata("file-1", "Book.pdf", "application/pdf", null, 200L);
        when(fileSearch.findByName("Book.pdf")).thenReturn(Optional.of(metadata));
        DocumentMetadataApplicationService service = new DocumentMetadataApplicationService(fileSearch);

        assertThat(service.findByExactName("Book.pdf")).containsExactly(metadata);

        verify(fileSearch).findByName("Book.pdf");
    }

    @Test
    void givenPartialFilenameWithoutExactDriveMatch_whenLookingUp_thenReturnsNoDocuments() throws IOException {
        GoogleDriveFileSearch fileSearch = mock(GoogleDriveFileSearch.class);
        when(fileSearch.findByName("German")).thenReturn(Optional.empty());
        DocumentMetadataApplicationService service = new DocumentMetadataApplicationService(fileSearch);

        assertThat(service.findByExactName("German")).isEmpty();

        verify(fileSearch).findByName("German");
    }

    @Test
    void givenBlankFilename_whenLookingUp_thenRejectsInput() {
        DocumentMetadataApplicationService service = new DocumentMetadataApplicationService(
                mock(GoogleDriveFileSearch.class));

        assertThatThrownBy(() -> service.findByExactName(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
