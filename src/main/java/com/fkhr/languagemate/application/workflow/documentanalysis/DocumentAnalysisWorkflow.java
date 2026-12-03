package com.fkhr.languagemate.application.workflow.documentanalysis;

import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;
import com.fkhr.languagemate.document.processing.PreparedDocumentChunk;
import com.fkhr.languagemate.integration.ai.AiChatClientProvider;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

/** Creates structured vocabulary and grammar candidates from prepared document chunks. */
@Service
public class DocumentAnalysisWorkflow {

    private static final String SYSTEM_PROMPT = """
            You analyse language-learning material and extract only information supported by the supplied text.
            Return vocabulary and grammar in the requested structured format.
            For each vocabulary item include its word, word type, translations, optional article and plural form,
            and useful examples only when supported by the text. Word types must be one of NOUN, VERB,
            ADJECTIVE, ADVERB, or EXPRESSION. For each grammar item include a concise title and explanation.
            Do not invent items when the text provides no evidence. Return empty arrays when no items are found.
            """;

    private final AiChatClientProvider chatClientProvider;

    public DocumentAnalysisWorkflow(AiChatClientProvider chatClientProvider) {
        this.chatClientProvider = Objects.requireNonNull(chatClientProvider);
    }

    public StructuredAnalysis analyze(
            List<PreparedDocumentChunk> chunks,
            RuntimeSettingsSnapshot settingsSnapshot) {
        Objects.requireNonNull(chunks, "Prepared document chunks must not be null");
        Objects.requireNonNull(settingsSnapshot, "Runtime settings snapshot must not be null");

        String learningLanguage = languageName(settingsSnapshot.activeLanguageId());
        String documentContent = formatChunks(chunks);
        ChatClient chatClient = chatClientProvider.clientFor(settingsSnapshot.activeChatProvider());
        StructuredAnalysis result = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user("Analyse the following document content for a learner of %s.\n\n%s"
                        .formatted(learningLanguage, documentContent))
                .call()
                .entity(StructuredAnalysis.class);
        if (result == null) {
            throw new IllegalStateException("The AI provider returned no document analysis");
        }
        return result;
    }

    private String formatChunks(List<PreparedDocumentChunk> chunks) {
        StringJoiner content = new StringJoiner("\n\n");
        for (PreparedDocumentChunk chunk : chunks) {
            Objects.requireNonNull(chunk, "Prepared document chunk must not be null");
            content.add("[Chunk %d%s%s]\n%s".formatted(
                    chunk.chunkIndex(),
                    chunk.pageNumber() == null ? "" : ", page " + chunk.pageNumber(),
                    chunk.lessonNumbers() == null ? "" : ", lessons " + chunk.lessonNumbers(),
                    chunk.content()));
        }
        return content.toString();
    }

    private String languageName(int languageId) {
        return switch (languageId) {
            case 1 -> "German";
            case 2 -> "English";
            default -> throw new IllegalArgumentException("Unsupported learning language ID: " + languageId);
        };
    }

    public record StructuredAnalysis(
            List<VocabularyCandidate> vocabulary,
            List<GrammarCandidate> grammar) {
    }

    public record VocabularyCandidate(
            String word,
            String wordType,
            String article,
            String pluralForm,
            List<String> translations,
            List<String> examples) {
    }

    public record GrammarCandidate(String title, String explanation) {
    }
}
