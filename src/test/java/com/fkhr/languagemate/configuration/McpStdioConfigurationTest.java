package com.fkhr.languagemate.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class McpStdioConfigurationTest {

    @Test
    void givenDefaultApplicationConfiguration_whenLoaded_thenUsesStdioAndKeepsBannerOff() throws IOException {
        PropertySource<?> application = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"))
                .getFirst();

        assertThat(application.getProperty("spring.ai.mcp.server.stdio")).isEqualTo(true);
        assertThat(application.getProperty("spring.main.banner-mode")).isEqualTo(false);
        assertThat(application.getProperty("logging.console.enabled")).isEqualTo(false);
        assertThat(application.getProperty("logging.file.name").toString())
                .contains(".languagemate/logs/language-mate.log");
    }
}
