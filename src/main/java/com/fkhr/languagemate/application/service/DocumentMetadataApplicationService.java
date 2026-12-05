package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/** Exposes exact Google Drive document metadata lookup as an application use case. */
@Service
public class DocumentMetadataApplicationService {

    private final GoogleDriveFileSearch fileSearch;

    public DocumentMetadataApplicationService(GoogleDriveFileSearch fileSearch) {
        this.fileSearch = Objects.requireNonNull(fileSearch);
    }

    public List<DriveFileMetadata> findByExactName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("Document filename must not be blank.");
        }
        try {
            return fileSearch.findByName(fileName).map(List::of).orElseGet(List::of);
        } catch (IOException exception) {
            throw new IllegalStateException("Google Drive exact-name lookup failed.", exception);
        }
    }
}
