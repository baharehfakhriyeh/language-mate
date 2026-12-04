package com.fkhr.languagemate.integration.ai.googledrive;

import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

/** Shared focused test context and test-profile properties for real Google Drive integration tests. */
@SpringJUnitConfig(
        classes = GoogleDriveTestConfiguration.class,
        initializers = ConfigDataApplicationContextInitializer.class
)
@ActiveProfiles("test")
abstract class GoogleDriveIntegrationTest {
}
