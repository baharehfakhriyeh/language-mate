package com.fkhr.languagemate.application.workflow.documentanalysis;

import com.fkhr.languagemate.application.settings.RuntimeSettingsSnapshot;
import com.fkhr.languagemate.document.processing.PreparedDocumentChunk;
import com.fkhr.languagemate.integration.ai.AiChatClientProvider;
import com.fkhr.languagemate.integration.ai.AiEmbedding;
import com.fkhr.languagemate.knowledge.KnowledgeEmbeddingText;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.Set;

/** Creates structured vocabulary and grammar candidates from prepared document chunks. */
@Service
public class DocumentAnalysisWorkflow {

    private static final String SYSTEM_PROMPT = """
            You analyse language-learning material and extract only information supported by the supplied text.
            Return vocabulary and grammar in the requested structured format.
            For each word with multiple applicable supported word types, return a separate vocabulary item for every applicable type.
            For each vocabulary item include its word, word type, translations, optional article and plural form,
            and useful examples only when supported by the text. Word types must be one of NOUN, VERB,
            ADJECTIVE, ADVERB, or EXPRESSION. For each grammar item include a concise title and explanation.
            For every selected item, provide the required translation and useful example sentences yourself,
            even when the document does not contain them. These are generated learning aids, not extracted document content.
            Treat the specific explanation as additional constraints on the requested analysis and
            apply it together with the user’s request, not as a replacement.
            Do not wait for user approval and do whatever you think is required for this task.
            Do not invent items when the text provides no evidence. Return empty arrays when no items are found.
            """;
    private static final Set<String> SUPPORTED_WORD_TYPES = Set.of(
            "NOUN", "VERB", "ADJECTIVE", "ADVERB", "EXPRESSION");

    private final AiChatClientProvider chatClientProvider;
    private final AiEmbedding aiEmbedding;

    public DocumentAnalysisWorkflow(AiChatClientProvider chatClientProvider, AiEmbedding aiEmbedding) {
        this.chatClientProvider = Objects.requireNonNull(chatClientProvider);
        this.aiEmbedding = Objects.requireNonNull(aiEmbedding);
    }

    public StructuredAnalysis analyze(String explanation,
            List<PreparedDocumentChunk> chunks,
            RuntimeSettingsSnapshot settingsSnapshot) {
        Objects.requireNonNull(chunks, "Prepared document chunks must not be null");
        Objects.requireNonNull(settingsSnapshot, "Runtime settings snapshot must not be null");

        String learningLanguage = languageName(settingsSnapshot.activeLanguageId());
        String documentContent = formatChunks(chunks);
        String analysisExplanation = Objects.requireNonNullElse(explanation, "");
        ChatClient chatClient = chatClientProvider.clientFor(settingsSnapshot.activeChatProvider());
        StructuredAnalysis result = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(("Analyse the following language-learning content for a learner of %s.\n" +
                        "\n\n%s\n\n" +
                        "Specific explanation:\n%s")
                        .formatted(learningLanguage, documentContent, analysisExplanation))
                .call()
                .entity(StructuredAnalysis.class, spec -> spec.validateSchema());
        if (result == null) {
            throw new IllegalStateException("The AI provider returned no document analysis");
        }
        return result;
    }

    public PreparedDocumentAnalysis prepare(
            StructuredAnalysis analysis,
            List<PreparedDocumentChunk> chunks,
            RuntimeSettingsSnapshot settingsSnapshot) {
        Objects.requireNonNull(settingsSnapshot, "Runtime settings snapshot must not be null");
        languageName(settingsSnapshot.activeLanguageId());
        validateAnalysis(analysis);
        validateChunks(chunks);

        String embeddingModel = aiEmbedding.modelName();
        List<PreparedDocumentAnalysis.PreparedVocabulary> vocabulary = analysis.vocabulary().stream()
                .map(candidate -> prepareVocabulary(candidate, embeddingModel))
                .toList();
        List<PreparedDocumentAnalysis.PreparedGrammar> grammar = analysis.grammar().stream()
                .map(candidate -> prepareGrammar(candidate, embeddingModel))
                .toList();
        List<PreparedDocumentAnalysis.EmbeddedDocumentChunk> embeddedChunks = chunks.stream()
                .map(chunk -> new PreparedDocumentAnalysis.EmbeddedDocumentChunk(
                        chunk, aiEmbedding.embed(chunk.content()), embeddingModel))
                .toList();

        return new PreparedDocumentAnalysis(settingsSnapshot.activeLanguageId(),
                vocabulary, grammar, embeddedChunks);
    }

    private void validateAnalysis(StructuredAnalysis analysis) {
        if (analysis == null) {
            throw new IllegalArgumentException("Document analysis must not be null");
        }
        if (analysis.vocabulary() == null) {
            throw new IllegalArgumentException("Vocabulary analysis must not be null");
        }
        if (analysis.grammar() == null) {
            throw new IllegalArgumentException("Grammar analysis must not be null");
        }
        for (int index = 0; index < analysis.vocabulary().size(); index++) {
            validateVocabulary(analysis.vocabulary().get(index), index);
        }
        for (int index = 0; index < analysis.grammar().size(); index++) {
            validateGrammar(analysis.grammar().get(index), index);
        }
    }

    private void validateVocabulary(VocabularyCandidate candidate, int index) {
        if (candidate == null) {
            throw new IllegalArgumentException("Vocabulary item %d must not be null".formatted(index));
        }
        requireNonBlank(candidate.word(), "Vocabulary item %d word".formatted(index));
        String wordType = normalizeWordType(candidate.wordType());
        if (!SUPPORTED_WORD_TYPES.contains(wordType)) {
            throw new IllegalArgumentException("Vocabulary item %d has unsupported word type: %s"
                    .formatted(index, candidate.wordType()));
        }
        if (candidate.translations() == null
                || candidate.translations().stream().noneMatch(this::isNonEmpty)) {
            throw new IllegalArgumentException("Vocabulary item %d must have at least one non-empty translation"
                    .formatted(index));
        }
    }

    private void validateGrammar(GrammarCandidate candidate, int index) {
        if (candidate == null) {
            throw new IllegalArgumentException("Grammar item %d must not be null".formatted(index));
        }
        requireNonBlank(candidate.title(), "Grammar item %d title".formatted(index));
        requireNonBlank(candidate.explanation(), "Grammar item %d explanation".formatted(index));
    }

    private void validateChunks(List<PreparedDocumentChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            throw new IllegalArgumentException("At least one prepared document chunk is required");
        }
        for (int index = 0; index < chunks.size(); index++) {
            PreparedDocumentChunk chunk = chunks.get(index);
            if (chunk == null) {
                throw new IllegalArgumentException("Prepared document chunk %d must not be null".formatted(index));
            }
            requireNonBlank(chunk.content(), "Prepared document chunk %d content".formatted(index));
        }
    }

    private PreparedDocumentAnalysis.PreparedVocabulary prepareVocabulary(
            VocabularyCandidate candidate,
            String embeddingModel) {
        List<String> translations = candidate.translations().stream()
                .filter(this::isNonEmpty)
                .toList();
        List<String> examples = candidate.examples() == null
                ? List.of()
                : candidate.examples().stream().filter(this::isNonEmpty).toList();
        String wordType = normalizeWordType(candidate.wordType());
        float[] embedding = aiEmbedding.embed(KnowledgeEmbeddingText.forVocabulary(
                candidate.word(), translations, candidate.article(), candidate.pluralForm()));
        return new PreparedDocumentAnalysis.PreparedVocabulary(
                candidate.word(), wordType, optionalValue(candidate.article()), optionalValue(candidate.pluralForm()),
                translations, examples, embedding, embeddingModel);
    }

    private PreparedDocumentAnalysis.PreparedGrammar prepareGrammar(
            GrammarCandidate candidate,
            String embeddingModel) {
        float[] embedding = aiEmbedding.embed(
                KnowledgeEmbeddingText.forGrammar(candidate.title(), candidate.explanation()));
        return new PreparedDocumentAnalysis.PreparedGrammar(
                candidate.title(), candidate.explanation(), embedding, embeddingModel);
    }

    private String normalizeWordType(String wordType) {
        return wordType == null ? "" : wordType.trim().toUpperCase(Locale.ROOT);
    }

    private boolean isNonEmpty(String value) {
        return value != null && !value.isBlank();
    }

    private void requireNonBlank(String value, String field) {
        if (!isNonEmpty(value)) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }

    private String optionalValue(String value) {
        return isNonEmpty(value) ? value : null;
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
