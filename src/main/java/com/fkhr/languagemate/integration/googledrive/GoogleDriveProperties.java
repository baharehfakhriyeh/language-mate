package com.fkhr.languagemate.integration.googledrive;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.stringtemplate.v4.ST;

import java.nio.file.Path;

@ConfigurationProperties(prefix = "languagemate.google.drive")
public record GoogleDriveProperties(Path credentialsPath, Path tokenDirectory, String folderId) {

}
