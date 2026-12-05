package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/** Exposes Google Drive document metadata search as an application use case. */
@Service
public class DocumentMetadataApplicationService {

    private final GoogleDriveFileSearch fileSearch;

    public DocumentMetadataApplicationService(GoogleDriveFileSearch fileSearch) {
        this.fileSearch = Objects.requireNonNull(fileSearch);
    }

    public List<DriveFileMetadata> search(String query) {
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Document search query must not be blank.");
        }
        try {
            return fileSearch.search(query);
        } catch (IOException exception) {
            throw new IllegalStateException("Google Drive document search failed.", exception);
        }
    }
}
