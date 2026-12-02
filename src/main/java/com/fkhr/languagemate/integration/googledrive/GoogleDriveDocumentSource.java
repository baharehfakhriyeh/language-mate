package com.fkhr.languagemate.integration.googledrive;

import com.fkhr.languagemate.document.processing.DocumentSource;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import org.springframework.stereotype.Component;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;

@Component
public class GoogleDriveDocumentSource implements DocumentSource {
    private final Drive drive;
    private final GoogleDriveFileSearch googleDriveFileSearch;

    public GoogleDriveDocumentSource(Drive drive, GoogleDriveFileSearch googleDriveFileSearch) {
        this.drive = drive;
        this.googleDriveFileSearch = googleDriveFileSearch;
    }

    @Override
    public InputStream openStream(String fileName) throws IOException {
       DriveFileMetadata fileMetadata = googleDriveFileSearch.findByName(fileName)
               .orElseThrow(
                       () -> new FileNotFoundException("Document not found in Google Drive")
               );
       return drive.files().get(fileMetadata.driveFileId())
               .executeMediaAsInputStream();
    }


}
