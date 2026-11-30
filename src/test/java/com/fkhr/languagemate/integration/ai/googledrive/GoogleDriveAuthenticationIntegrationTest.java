package com.fkhr.languagemate.integration.ai.googledrive;

import com.fkhr.languagemate.integration.googledrive.GoogleDriveCredentialProvider;
import com.google.api.client.auth.oauth2.Credential;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
public class GoogleDriveAuthenticationIntegrationTest {
    @Autowired
    private GoogleDriveCredentialProvider credentialProvider;

    @Test
    void givenCredential_WhenAuthenticateWithGoogleDrive_ThenSuccessfulAuthentication() throws IOException {
        Credential credential = credentialProvider.getCredential();

        assertThat(credential).isNotNull();
        assertThat(credential.getAccessToken()).isNotBlank();
        assertThat(credential.getRefreshToken()).isNotBlank();
    }
}
