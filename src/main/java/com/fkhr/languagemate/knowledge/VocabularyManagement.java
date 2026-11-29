package com.fkhr.languagemate.knowledge;

import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.knowledge.model.VocabularyEmbedding;
import com.fkhr.languagemate.knowledge.repository.VocabularyEmbeddingRepository;
import com.fkhr.languagemate.knowledge.repository.VocabularyRepository;
import com.fkhr.languagemate.integration.ai.AiEmbedding;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
public class VocabularyManagement {

    private final VocabularyRepository vocabularyRepository;
    private final VocabularyEmbeddingRepository embeddingRepository;
    private final AiEmbedding aiEmbedding;

    public VocabularyManagement(
            VocabularyRepository vocabularyRepository,
            VocabularyEmbeddingRepository embeddingRepository,
            AiEmbedding aiEmbedding) {
        this.vocabularyRepository = Objects.requireNonNull(vocabularyRepository);
        this.embeddingRepository = Objects.requireNonNull(embeddingRepository);
        this.aiEmbedding = Objects.requireNonNull(aiEmbedding);
    }

    @Transactional
    public Vocabulary create(Vocabulary vocabulary) {
        validate(vocabulary);
        String normalizedWord = normalize(vocabulary.word());
        ensureUnique(vocabulary, normalizedWord);
        String embeddingText = embeddingText(vocabulary);
        float[] embedding = aiEmbedding.embed(embeddingText);
        Instant now = Instant.now();
        Vocabulary toSave = new Vocabulary(
                null,
                vocabulary.languageId(),
                vocabulary.wordTypeId(),
                vocabulary.analysisId(),
                vocabulary.word(),
                normalizedWord,
                vocabulary.article(),
                vocabulary.pluralForm(),
                List.copyOf(vocabulary.translations()),
                vocabulary.examples() == null ? List.of() : List.copyOf(vocabulary.examples()),
                now,
                now);
        Vocabulary saved = vocabularyRepository.save(toSave);
        embeddingRepository.save(new VocabularyEmbedding(
                requirePersistedId(saved), embedding, aiEmbedding.modelName(), Instant.now()));
        return saved;
    }

    @Transactional
    public Vocabulary update(Vocabulary vocabulary) {
        validate(vocabulary);
        if (vocabulary.id() == null) {
            throw new IllegalArgumentException("Vocabulary ID is required for update");
        }
        Vocabulary existing = vocabularyRepository.findById(vocabulary.id())
                .orElseThrow(() -> new IllegalArgumentException("Vocabulary not found: " + vocabulary.id()));
        String normalizedWord = normalize(vocabulary.word());
        ensureUnique(vocabulary, normalizedWord);
        String embeddingText = embeddingText(vocabulary);
        boolean embeddingChanged = !embeddingText.equals(embeddingText(existing));
        boolean embeddingMissing = embeddingRepository.findByVocabularyId(existing.id()).isEmpty();
        float[] embedding = embeddingChanged || embeddingMissing ? aiEmbedding.embed(embeddingText) : null;
        Vocabulary toSave = new Vocabulary(
                existing.id(),
                vocabulary.languageId(),
                vocabulary.wordTypeId(),
                vocabulary.analysisId(),
                vocabulary.word(),
                normalizedWord,
                vocabulary.article(),
                vocabulary.pluralForm(),
                List.copyOf(vocabulary.translations()),
                vocabulary.examples() == null ? List.of() : List.copyOf(vocabulary.examples()),
                existing.createdAt(),
                Instant.now());
        Vocabulary saved = vocabularyRepository.save(toSave);
        if (embedding != null) {
            embeddingRepository.save(new VocabularyEmbedding(
                    saved.id(), embedding, aiEmbedding.modelName(), Instant.now()));
        }
        return saved;
    }

    public List<Vocabulary> findByFilters(int languageId, Long wordTypeId, Long analysisId, Integer lessonNumber) {
        return vocabularyRepository.findByFilters(languageId, wordTypeId, analysisId, lessonNumber);
    }

    public void delete(long id) {
        vocabularyRepository.deleteById(id);
    }

    private void validate(Vocabulary vocabulary) {
        Objects.requireNonNull(vocabulary, "Vocabulary must not be null");
        if (vocabulary.languageId() <= 0) {
            throw new IllegalArgumentException("Language ID must be positive");
        }
        if (vocabulary.wordTypeId() <= 0) {
            throw new IllegalArgumentException("Word type ID must be positive");
        }
        if (vocabulary.word() == null || normalize(vocabulary.word()).isEmpty()) {
            throw new IllegalArgumentException("Word must not be empty");
        }
        if (vocabulary.translations() == null
                || vocabulary.translations().stream().noneMatch(this::isNonEmpty)) {
            throw new IllegalArgumentException("At least one non-empty translation is required");
        }
    }

    private void ensureUnique(Vocabulary vocabulary, String normalizedWord) {
        vocabularyRepository.findByLanguageIdAndNormalizedWordAndWordTypeId(
                        vocabulary.languageId(), normalizedWord, vocabulary.wordTypeId())
                .filter(existing -> !Objects.equals(existing.id(), vocabulary.id()))
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("Vocabulary already exists for the language, word, and word type");
                });
    }

    private boolean isNonEmpty(String value) {
        return value != null && !value.isBlank();
    }

    private String normalize(String word) {
        return word == null ? "" : word.trim().replaceAll("\\s+", " ").toLowerCase(java.util.Locale.ROOT);
    }

    private String embeddingText(Vocabulary vocabulary) {
        StringBuilder text = new StringBuilder("Word: ").append(vocabulary.word())
                .append("\nTranslations: ").append(vocabulary.translations().stream()
                        .filter(this::isNonEmpty)
                        .collect(java.util.stream.Collectors.joining("; ")));
        appendOptionalField(text, "Article", vocabulary.article());
        appendOptionalField(text, "Plural form", vocabulary.pluralForm());
        return text.toString();
    }

    private void appendOptionalField(StringBuilder text, String label, String value) {
        if (isNonEmpty(value)) {
            text.append('\n').append(label).append(": ").append(value);
        }
    }

    private long requirePersistedId(Vocabulary vocabulary) {
        if (vocabulary.id() == null) {
            throw new IllegalStateException("Saved vocabulary did not have a generated ID");
        }
        return vocabulary.id();
    }
}
