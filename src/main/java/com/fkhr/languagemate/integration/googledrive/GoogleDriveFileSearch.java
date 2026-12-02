package com.fkhr.languagemate.integration.googledrive;

import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.FileList;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;


import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
public class GoogleDriveFileSearch {
    private static final String FIELDS = "nextPageToken,files(id,name,mimeType,webViewLink,size)";
    private static final String SUPPORTED_FILE_TYPES =
            "mimeType = 'application/pdf' or " +
                    "mimeType = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' or " +
                    "mimeType = 'text/plain'";

    private final Drive drive;
    private final GoogleDriveProperties properties;

    public GoogleDriveFileSearch(Drive drive, GoogleDriveProperties properties) {
        this.drive = drive;
        this.properties = properties;
    }

    public Optional<DriveFileMetadata> findByName(String fileName) throws IOException {
        if(fileName == null || fileName.isBlank()){
            throw new IllegalArgumentException("File name must not be blank.");
        }

        String query = "'" + properties.folderId() +
                "' in parents and trashed = false and (" +
                SUPPORTED_FILE_TYPES + ")" +
                " and name = '" + escapeQueryValue(fileName) + "'";

        FileList result = drive.files()
                .list()
                .setQ(query)
                .setFields(FIELDS)
                .setPageSize(2)
                .execute();
        if(result.getFiles() == null || result.getFiles().isEmpty()){
            return Optional.empty();
        }
        if(result.getFiles().size() > 1){
            throw new IOException("Multiple files with the exact name '" + fileName
                    + "' were found in the configured folder.");
        }

        return Optional.of(toMetadata(result.getFiles().getFirst()));
    }

    public List<DriveFileMetadata> search(String searchTerm) throws IOException {
        String query = "'" + properties.folderId() +
                "' in parents and trashed = false and (" +
                SUPPORTED_FILE_TYPES + ")";
        if (searchTerm != null && !searchTerm.isBlank()) {
            query += " and name contains '" + escapeQueryValue(searchTerm) + "'";
        }

        List<DriveFileMetadata> files = new ArrayList<>();
        String pageToken = null;

        do {
            FileList result = drive.files()
                    .list()
                    .setQ(query)
                    .setFields(FIELDS)
                    .setPageSize(100)//todo: read from config
                    .setPageToken(pageToken)
                    .execute();
            if (result.getFiles() != null) {
                files.addAll(
                        result.getFiles()
                                .stream()
                                .map(this::toMetadata)
                                .toList()
                );
            }
            pageToken = result.getNextPageToken();

        } while (pageToken != null);

        return List.copyOf(files);
    }

    private static @NonNull String escapeQueryValue(String value) {
        return value.replace("\\", "\\\\")
                .replace("'", "\\'");
    }

    private DriveFileMetadata toMetadata(File file) {
        return new DriveFileMetadata(
                file.getId(),
                file.getName(),
                file.getMimeType(),
                file.getWebViewLink(),
                file.getSize()
        );
    }


}
