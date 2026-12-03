package com.fkhr.languagemate.knowledge;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Builds the text representation used to embed saved vocabulary and grammar. */
public final class KnowledgeEmbeddingText {

    private KnowledgeEmbeddingText() {
    }

    public static String forVocabulary(
            String word,
            List<String> translations,
            String article,
            String pluralForm) {
        Objects.requireNonNull(translations, "Vocabulary translations must not be null");
        StringBuilder text = new StringBuilder("Word: ").append(word)
                .append("\nTranslations: ").append(translations.stream()
                        .filter(KnowledgeEmbeddingText::isNonEmpty)
                        .collect(Collectors.joining("; ")));
        appendOptionalField(text, "Article", article);
        appendOptionalField(text, "Plural form", pluralForm);
        return text.toString();
    }

    public static String forGrammar(String title, String explanation) {
        return "Title: %s\nExplanation: %s".formatted(title, explanation);
    }

    private static void appendOptionalField(StringBuilder text, String label, String value) {
        if (isNonEmpty(value)) {
            text.append('\n').append(label).append(": ").append(value);
        }
    }

    private static boolean isNonEmpty(String value) {
        return value != null && !value.isBlank();
    }
}
