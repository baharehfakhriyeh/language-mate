package com.fkhr.languagemate.application.workflow.documentanalysis;

import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;
import com.fkhr.languagemate.application.settings.SettingsManagement.ChatProvider;
import com.fkhr.languagemate.document.processing.PreparedDocumentChunk;
import com.fkhr.languagemate.integration.ai.AiChatClientProvider;
import com.fkhr.languagemate.integration.ai.AiEmbedding;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DocumentAnalysisWorkflowTest {

    @Test
    void givenPreparedChunksAndGermanSnapshot_whenAnalyze_thenReturnsStructuredCandidatesAndUsesGemini() {
        ChatModel geminiModel = chatModelWithResponse("""
                {
                  "vocabulary": [{
                    "word": "Haus", "wordType": "NOUN", "article": "das",
                    "pluralForm": "Häuser", "translations": ["house"], "examples": ["Das Haus ist groß."]
                  }],
                  "grammar": [{"title": "Present tense", "explanation": "The verb form describes the present."}]
                }
                """);
        ChatModel groqModel = mock(ChatModel.class);
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        when(provider.clientFor(ChatProvider.GEMINI)).thenReturn(ChatClient.builder(geminiModel).build());
        DocumentAnalysisWorkflow workflow = new DocumentAnalysisWorkflow(provider, mock(AiEmbedding.class));

        DocumentAnalysisWorkflow.StructuredAnalysis result = workflow.analyze(
                "Focus on household vocabulary.",
                List.of(new PreparedDocumentChunk(0, "Das Haus ist groß.", 3, List.of(2))),
                new RuntimeSettingsSnapshot(1, ChatProvider.GEMINI));

        assertEquals("Haus", result.vocabulary().getFirst().word());
        assertEquals("NOUN", result.vocabulary().getFirst().wordType());
        assertEquals(List.of("house"), result.vocabulary().getFirst().translations());
        assertEquals("Present tense", result.grammar().getFirst().title());

        var promptCaptor = org.mockito.ArgumentCaptor.forClass(Prompt.class);
        verify(geminiModel).call(promptCaptor.capture());
        String promptText = promptCaptor.getValue().toString();
        assertTrue(promptText.contains("German"));
        assertTrue(promptText.contains("Das Haus ist groß."));
        assertTrue(promptText.contains("Focus on household vocabulary."));
        assertTrue(promptText.contains("page 3"));
        assertTrue(promptText.contains("lessons [2]"));
        verify(provider).clientFor(ChatProvider.GEMINI);
        verifyNoInteractions(groqModel);
    }

    @Test
    void givenEnglishGroqSnapshot_whenAnalyze_thenUsesCapturedProviderAndLanguage() {
        ChatModel groqModel = chatModelWithResponse("{\"vocabulary\":[],\"grammar\":[]}");
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        when(provider.clientFor(ChatProvider.GROQ)).thenReturn(ChatClient.builder(groqModel).build());
        DocumentAnalysisWorkflow workflow = new DocumentAnalysisWorkflow(provider, mock(AiEmbedding.class));

        workflow.analyze(null, List.of(new PreparedDocumentChunk(1, "The learner reads.", null, null)),
                new RuntimeSettingsSnapshot(2, ChatProvider.GROQ));

        var promptCaptor = org.mockito.ArgumentCaptor.forClass(Prompt.class);
        verify(groqModel).call(promptCaptor.capture());
        assertTrue(promptCaptor.getValue().toString().contains("English"));
        assertTrue(!promptCaptor.getValue().toString().contains("null"));
        verify(provider).clientFor(ChatProvider.GROQ);
    }

    @Test
    void givenTruncatedStructuredResponse_whenAnalyze_thenRetriesAndReturnsCorrectedCandidates() {
        ChatModel groqModel = mock(ChatModel.class);
        when(groqModel.getOptions()).thenReturn(OpenAiChatOptions.builder().model("test-model").build());
        when(groqModel.call(any(Prompt.class))).thenReturn(
                response("{\"vocabulary\":[{\"word\":\"gehen\",\"wordType\":\"VERB\""),
                response("{\"vocabulary\":[{\"word\":\"gehen\",\"wordType\":\"VERB\","
                        + "\"article\":\"\",\"pluralForm\":\"\",\"translations\":[\"to go\"],"
                        + "\"examples\":[]}],\"grammar\":[]}"));
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        when(provider.clientFor(ChatProvider.GROQ)).thenReturn(ChatClient.builder(groqModel).build());
        DocumentAnalysisWorkflow workflow = new DocumentAnalysisWorkflow(provider, mock(AiEmbedding.class));

        DocumentAnalysisWorkflow.StructuredAnalysis result = workflow.analyze(
                "",
                List.of(new PreparedDocumentChunk(1, "Sie gehen nach Hause.", 2, null)),
                new RuntimeSettingsSnapshot(1, ChatProvider.GROQ));

        assertEquals("gehen", result.vocabulary().getFirst().word());
        assertEquals(List.of("to go"), result.vocabulary().getFirst().translations());
        verify(groqModel, org.mockito.Mockito.times(2)).call(any(Prompt.class));
    }

    @Test
    void givenProviderFailure_whenAnalyze_thenPropagatesFailure() {
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        RuntimeException expected = new IllegalStateException("provider failed");
        when(provider.clientFor(ChatProvider.GEMINI)).thenThrow(expected);
        DocumentAnalysisWorkflow workflow = new DocumentAnalysisWorkflow(provider, mock(AiEmbedding.class));

        RuntimeException actual = assertThrows(RuntimeException.class,
                () -> workflow.analyze("", List.of(new PreparedDocumentChunk(0, "Text", null, null)),
                        new RuntimeSettingsSnapshot(1, ChatProvider.GEMINI)));

        assertSame(expected, actual);
    }

    @Test
    void givenUnsupportedLanguageId_whenAnalyze_thenRejectsBeforeCallingProvider() {
        AiChatClientProvider provider = mock(AiChatClientProvider.class);
        DocumentAnalysisWorkflow workflow = new DocumentAnalysisWorkflow(provider, mock(AiEmbedding.class));

        assertThrows(IllegalArgumentException.class,
                () -> workflow.analyze("", List.of(), new RuntimeSettingsSnapshot(99, ChatProvider.GEMINI)));

        verifyNoInteractions(provider);
    }

    private ChatModel chatModelWithResponse(String text) {
        ChatModel model = mock(ChatModel.class);
        when(model.getOptions()).thenReturn(OpenAiChatOptions.builder().model("test-model").build());
        when(model.call(any(Prompt.class))).thenReturn(response(text));
        return model;
    }

    private ChatResponse response(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))),
                ChatResponseMetadata.builder().usage(new DefaultUsage(0, 0, 0)).build());
    }
}
