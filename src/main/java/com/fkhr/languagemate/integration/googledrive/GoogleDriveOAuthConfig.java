package com.fkhr.languagemate.integration.googledrive;


import com.google.api.client.googleapis.GoogleUtils;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.drive.DriveScopes;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.List;

@Configuration()
@EnableConfigurationProperties(GoogleDriveProperties.class)
public class GoogleDriveOAuthConfig {
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();

    @Bean
    public HttpTransport googleHttpTransport() throws GeneralSecurityException, IOException {
        return new NetHttpTransport();
    }

    @Bean
    public GoogleClientSecrets googleClientSecrets(GoogleDriveProperties properties) throws IOException {
        Path credentialsPath = properties.credentialsPath();
        try (var reader = Files.newBufferedReader(credentialsPath)) {
            return GoogleClientSecrets.load(JSON_FACTORY, reader);
        }
    }

    @Bean
    public FileDataStoreFactory googleTokenDataStore(GoogleDriveProperties properties) throws IOException {
        Path tokenDirectory = properties.tokenDirectory();
        Files.createDirectories(tokenDirectory);
        return new FileDataStoreFactory(tokenDirectory.toFile());
    }

    @Bean
    public GoogleAuthorizationCodeFlow googleAuthorizationCodeFlow(
            HttpTransport httpTransport,
            GoogleClientSecrets clientSecrets,
            FileDataStoreFactory tokenDataStore) throws IOException {
        return new GoogleAuthorizationCodeFlow.Builder(
                    httpTransport,
                    JSON_FACTORY,
                    clientSecrets,
                    List.of(DriveScopes.DRIVE_READONLY)
                )
                .setDataStoreFactory(tokenDataStore)
                .setAccessType("offline")
                .build();
    }



}
