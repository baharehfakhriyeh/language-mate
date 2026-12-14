package com.fkhr.languagemate.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class McpStreamableHttpConfigurationTest {

    @Test
    void givenDefaultConfiguration_whenLoaded_thenSelectsLoopbackStreamableHttp() throws IOException {
        PropertySource<?> application = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"))
                .getFirst();

        assertThat(application.getProperty("spring.ai.mcp.server.protocol")).isEqualTo("STREAMABLE");
        assertThat(application.getProperty("spring.ai.mcp.server.stdio")).isNull();
        assertThat(application.getProperty("spring.main.web-application-type")).isNull();
        assertThat(application.getProperty("server.address")).isEqualTo("127.0.0.1");
        assertThat(application.getProperty("spring.main.banner-mode")).isEqualTo(false);
        assertThat(application.getProperty("management.endpoints.web.exposure.include")).isEqualTo("health");
        assertThat(application.getProperty("management.endpoint.health.probes.enabled")).isEqualTo(true);
        assertThat(application.getProperty("management.endpoint.health.group.liveness.include"))
                .isEqualTo("livenessState");
        assertThat(application.getProperty("server.shutdown")).isEqualTo("graceful");
        assertThat(application.getProperty("spring.lifecycle.timeout-per-shutdown-phase")).isEqualTo("30s");
    }
}
