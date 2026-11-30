package com.fkhr.languagemate.integration.googledrive;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.drive.Drive;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.io.IOException;

@Configuration
public class GoogleDriveConfig {
    private static final String APPLICATION_NAME = "LanguageMate";//todo: read from config

    @Bean
    @Lazy
    public Drive googleDrive(
            HttpTransport httpTransport,
            GoogleDriveCredentialProvider credentialProvider) throws IOException{
        Credential credential = credentialProvider.getCredential();
        return new Drive.Builder(
                    httpTransport,
                    GsonFactory.getDefaultInstance(),
                    credential
                )
                .setApplicationName(APPLICATION_NAME)
                .build();
    }

}
