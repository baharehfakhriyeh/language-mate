package com.fkhr.languagemate.integration.googledrive;

import com.fkhr.languagemate.document.processing.DocumentSource;
import com.google.api.services.drive.Drive;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;

@Component
public class GoogleDriveDocumentSource implements DocumentSource {
    private final Drive drive;

    public GoogleDriveDocumentSource(Drive drive) {
        this.drive = drive;
    }

    @Override
    public InputStream openStream(String sourceId) throws IOException {
       if (sourceId == null || sourceId.isBlank()) {
           throw new IllegalArgumentException("Google Drive file ID must not be blank.");
       }
       return drive.files().get(sourceId).executeMediaAsInputStream();
    }


}
