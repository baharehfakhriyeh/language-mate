package com.fkhr.languagemate.integration.googledrive;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class GoogleDriveCredentialProvider {
    private final GoogleAuthorizationCodeFlow authorizationCodeFlow;

    public GoogleDriveCredentialProvider(GoogleAuthorizationCodeFlow authorizationCodeFlow) {
        this.authorizationCodeFlow = authorizationCodeFlow;
    }

    public Credential getCredential() throws IOException{
        LocalServerReceiver receiver = new LocalServerReceiver.Builder()
                .setPort(8888)//todo: read from configuration
                .build();
        AuthorizationCodeInstalledApp authorization =
                new AuthorizationCodeInstalledApp(authorizationCodeFlow, receiver);
        return authorization.authorize("user");
    }

}
