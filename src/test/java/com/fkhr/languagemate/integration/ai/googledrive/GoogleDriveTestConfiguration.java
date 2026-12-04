package com.fkhr.languagemate.integration.ai.googledrive;

import com.fkhr.languagemate.integration.googledrive.GoogleDriveConfig;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveCredentialProvider;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveDocumentSource;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveFileSearch;
import com.fkhr.languagemate.integration.googledrive.GoogleDriveOAuthConfig;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** Minimal Spring context for tests that exercise the real Google Drive integration. */
@Configuration(proxyBeanMethods = false)
@Import({
        GoogleDriveOAuthConfig.class,
        GoogleDriveConfig.class,
        GoogleDriveCredentialProvider.class,
        GoogleDriveFileSearch.class,
        GoogleDriveDocumentSource.class
})
class GoogleDriveTestConfiguration {
}
