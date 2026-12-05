package com.fkhr.languagemate.mcp;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fkhr.languagemate.agent.AgentResponse;
import com.fkhr.languagemate.agent.LanguageMateAgent;
import com.fkhr.languagemate.application.service.AnalysisApprovalResult;
import com.fkhr.languagemate.application.service.AnalysisApprovalService;
import com.fkhr.languagemate.application.service.DocumentMetadataApplicationService;
import com.fkhr.languagemate.application.service.SettingsApplicationService;
import com.fkhr.languagemate.application.service.SettingsApplicationService.SettingsView;
import com.fkhr.languagemate.integration.googledrive.DriveFileMetadata;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.method.tool.utils.McpJsonSchemaGenerator;
import org.springframework.ai.util.JacksonUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class McpOutputSchemaTest {

    private final JsonMapper mapper = JacksonUtils.getDefaultJsonMapper();

    @Test
    void givenSuccessfulAndFailureToolResponses_whenValidatedAgainstGeneratedSchemas_thenAllAreValid() {
        LanguageMateAgent agent = mock(LanguageMateAgent.class);
        DocumentMetadataApplicationService metadata = mock(DocumentMetadataApplicationService.class);
        AnalysisApprovalService approval = mock(AnalysisApprovalService.class);
        SettingsApplicationService settings = mock(SettingsApplicationService.class);
        LanguageMateMcpTools tools = new LanguageMateMcpTools(agent, metadata, approval, settings);

        when(agent.process(any())).thenReturn(AgentResponse.completed("Done."), AgentResponse.failed("hidden"));
        when(metadata.findByExactName("Book.pdf")).thenReturn(List.of(
                new DriveFileMetadata("file-1", "Book.pdf", "application/pdf", "https://drive/file-1", null)));
        when(approval.approve("pending-1")).thenReturn(new AnalysisApprovalResult(22, 2, 1, 3));
        when(settings.getSettings()).thenReturn(new SettingsView(1, "de", "German", "GEMINI"));
        when(settings.changeActiveLanguage(2)).thenReturn(new SettingsView(2, "en", "English", "GROQ"));
        when(settings.changeActiveAiProvider("GROQ")).thenReturn(new SettingsView(2, "en", "English", "GROQ"));
        when(settings.changeActiveLanguage(0)).thenThrow(new IllegalArgumentException("Unsupported language."));
        when(settings.changeActiveAiProvider("BAD")).thenThrow(new IllegalArgumentException("Unsupported provider."));

        assertValidForTool(tools, "process_request", tools.processRequest("hello"));
        assertValidForTool(tools, "process_request", tools.processRequest("fail"));
        assertValidForTool(tools, "get_document_metadata", tools.getDocumentMetadata("Book"));
        assertValidForTool(tools, "get_document_metadata", tools.getDocumentMetadata(" "));
        assertValidForTool(tools, "approve_analysis", tools.approveAnalysis("pending-1"));
        assertValidForTool(tools, "approve_analysis", tools.approveAnalysis(" "));
        assertValidForTool(tools, "reject_analysis", tools.rejectAnalysis("pending-1"));
        assertValidForTool(tools, "reject_analysis", tools.rejectAnalysis(" "));
        assertValidForTool(tools, "get_settings", tools.getSettings());
        when(settings.getSettings()).thenThrow(new IllegalStateException("internal details"));
        assertValidForTool(tools, "get_settings", tools.getSettings());
        assertValidForTool(tools, "change_active_language", tools.changeActiveLanguage(2));
        assertValidForTool(tools, "change_active_language", tools.changeActiveLanguage(0));
        assertValidForTool(tools, "change_active_ai_provider", tools.changeActiveAiProvider("GROQ"));
        assertValidForTool(tools, "change_active_ai_provider", tools.changeActiveAiProvider("BAD"));
    }

    @Test
    void givenGeneratedSchemas_whenInspectingToolDefinitions_thenSevenContractsRemainSchemaEnabled() {
        List<Method> methods = List.of(LanguageMateMcpTools.class.getDeclaredMethods()).stream()
                .filter(method -> method.isAnnotationPresent(McpTool.class)).toList();

        assertThat(methods).hasSize(7);
        assertThat(methods).allSatisfy(method -> {
            assertThat(method.getAnnotation(McpTool.class).generateOutputSchema()).isTrue();
            assertThat(McpJsonSchemaGenerator.generateFromClass(method.getReturnType())).isNotBlank();
        });
    }

    private void assertValidForTool(LanguageMateMcpTools tools, String toolName, Object response) {
        Method method = List.of(LanguageMateMcpTools.class.getDeclaredMethods()).stream()
                .filter(candidate -> candidate.isAnnotationPresent(McpTool.class))
                .filter(candidate -> candidate.getAnnotation(McpTool.class).name().equals(toolName))
                .findFirst().orElseThrow();
        String schemaJson = McpJsonSchemaGenerator.generateFromClass(method.getReturnType());
        JsonNode schema = mapper.readTree(schemaJson);
        JsonNode payload = mapper.readTree(mapper.writeValueAsString(response));

        assertThat(response.getClass().getAnnotation(JsonInclude.class)).isNotNull();
        assertThatNoException().as("%s response %s conforms to generated output schema", toolName, payload)
                .isThrownBy(() -> validate(schema, payload, "$"));
    }

    /** Validates the JSON Schema keywords emitted for these tool response records. */
    private static void validate(JsonNode schema, JsonNode value, String path) {
        JsonNode type = schema.get("type");
        if (type != null && !typeMatches(type, value)) {
            throw new AssertionError(path + " has JSON type " + jsonType(value) + ", expected " + type);
        }
        JsonNode allowed = schema.get("enum");
        if (allowed != null && allowed.valueStream().noneMatch(value::equals)) {
            throw new AssertionError(path + " value " + value + " is not in enum " + allowed);
        }
        if (value.isObject()) {
            JsonNode required = schema.get("required");
            if (required != null) {
                required.forEach(name -> {
                    if (!value.has(name.asString())) {
                        throw new AssertionError(path + " is missing required property " + name.asString());
                    }
                });
            }
            JsonNode properties = schema.get("properties");
            if (properties != null) {
                value.properties().forEach(entry -> {
                    JsonNode propertySchema = properties.get(entry.getKey());
                    if (propertySchema != null) {
                        validate(propertySchema, entry.getValue(), path + "." + entry.getKey());
                    }
                });
            }
        }
        if (value.isArray() && schema.has("items")) {
            value.forEach(item -> validate(schema.get("items"), item, path + "[]"));
        }
    }

    private static boolean typeMatches(JsonNode schemaType, JsonNode value) {
        if (schemaType.isArray()) {
            return schemaType.valueStream().anyMatch(type -> typeMatches(type, value));
        }
        return switch (schemaType.asString()) {
            case "object" -> value.isObject();
            case "array" -> value.isArray();
            case "string" -> value.isString();
            case "integer" -> value.isIntegralNumber();
            case "number" -> value.isNumber();
            case "boolean" -> value.isBoolean();
            case "null" -> value.isNull();
            default -> true;
        };
    }

    private static String jsonType(JsonNode value) {
        if (value.isObject()) return "object";
        if (value.isArray()) return "array";
        if (value.isString()) return "string";
        if (value.isNumber()) return "number";
        if (value.isBoolean()) return "boolean";
        return "null";
    }
}
