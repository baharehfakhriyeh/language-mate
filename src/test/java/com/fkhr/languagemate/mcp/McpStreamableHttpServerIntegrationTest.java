package com.fkhr.languagemate.mcp;

import com.fkhr.languagemate.agent.LanguageMateAgent;
import com.fkhr.languagemate.application.service.AnalysisApprovalService;
import com.fkhr.languagemate.application.service.DocumentMetadataApplicationService;
import com.fkhr.languagemate.application.service.SettingsApplicationService;
import com.fkhr.languagemate.mcp.security.LocalMcpRequestSecurityFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@SpringBootTest(
        classes = McpStreamableHttpServerIntegrationTest.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.address=127.0.0.1",
                "spring.ai.mcp.server.protocol=STREAMABLE",
                "spring.ai.mcp.server.enabled=true",
                "spring.main.banner-mode=off",
                "logging.file.name=target/test-logs/mcp-http-test.log"
        })
class McpStreamableHttpServerIntegrationTest {

    @Value("${local.server.port}")
    private int port;

    @Test
    void givenStreamableHttpServer_whenInitializingAndListingTools_thenReturnsAllRegisteredTools() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        URI endpoint = URI.create("http://127.0.0.1:" + port + "/mcp");
        HttpResponse<String> initialization = post(client, endpoint,
                """
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":{
                  "protocolVersion":"2025-03-26","capabilities":{},
                  "clientInfo":{"name":"languagemate-test","version":"1"}}}
                """, null);

        assertThat(initialization.statusCode()).isEqualTo(200);

        String sessionId = initialization.headers().firstValue("Mcp-Session-Id").orElse(null);
        String initializedBody = "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}";
        HttpRequest.Builder initialized = request(endpoint);
        addSession(initialized, sessionId);
        client.send(initialized.POST(HttpRequest.BodyPublishers.ofString(initializedBody)).build(),
                HttpResponse.BodyHandlers.ofString());

        HttpResponse<String> tools = post(client, endpoint,
                "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}", sessionId);

        assertThat(tools.statusCode()).isEqualTo(200);
        assertThat(tools.body()).contains(
                "process_request", "get_document_metadata", "approve_analysis", "reject_analysis",
                "get_settings", "change_active_language", "change_active_ai_provider");
    }

    private HttpResponse<String> post(HttpClient client, URI endpoint, String body, String sessionId)
            throws Exception {
        HttpRequest.Builder request = request(endpoint);
        addSession(request, sessionId);
        return client.send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(URI endpoint) {
        return HttpRequest.newBuilder(endpoint)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .header("MCP-Protocol-Version", "2025-03-26");
    }

    private void addSession(HttpRequest.Builder request, String sessionId) {
        if (sessionId != null) {
            request.header("Mcp-Session-Id", sessionId);
        }
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            FlywayAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class
    })
    @Import({LanguageMateMcpTools.class, LocalMcpRequestSecurityFilter.class, MockApplicationServices.class})
    static class TestApplication {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class MockApplicationServices {

        @Bean
        LanguageMateAgent languageMateAgent() {
            return mock(LanguageMateAgent.class);
        }

        @Bean
        DocumentMetadataApplicationService documentMetadataApplicationService() {
            return mock(DocumentMetadataApplicationService.class);
        }

        @Bean
        AnalysisApprovalService analysisApprovalService() {
            return mock(AnalysisApprovalService.class);
        }

        @Bean
        SettingsApplicationService settingsApplicationService() {
            return mock(SettingsApplicationService.class);
        }
    }
}
