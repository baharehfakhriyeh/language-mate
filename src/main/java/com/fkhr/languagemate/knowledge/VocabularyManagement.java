package com.fkhr.languagemate.knowledge;

import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.knowledge.model.VocabularyEmbedding;
import com.fkhr.languagemate.knowledge.repository.VocabularyEmbeddingRepository;
import com.fkhr.languagemate.knowledge.repository.VocabularyRepository;
import com.fkhr.languagemate.knowledge.repository.WordTypeRepository;
import com.fkhr.languagemate.integration.ai.AiEmbedding;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Service
public class VocabularyManagement {

    private final VocabularyRepository vocabularyRepository;
    private final VocabularyEmbeddingRepository embeddingRepository;
    private final WordTypeRepository wordTypeRepository;
    private final AiEmbedding aiEmbedding;

    public VocabularyManagement(
            VocabularyRepository vocabularyRepository,
            VocabularyEmbeddingRepository embeddingRepository,
            WordTypeRepository wordTypeRepository,
            AiEmbedding aiEmbedding) {
        this.vocabularyRepository = Objects.requireNonNull(vocabularyRepository);
        this.embeddingRepository = Objects.requireNonNull(embeddingRepository);
        this.wordTypeRepository = Objects.requireNonNull(wordTypeRepository);
        this.aiEmbedding = Objects.requireNonNull(aiEmbedding);
    }

    @Transactional
    public Vocabulary create(Vocabulary vocabulary) {
        validate(vocabulary);
        String normalizedWord = normalize(vocabulary.word());
        ensureUnique(vocabulary, normalizedWord);
        String embeddingText = KnowledgeEmbeddingText.forVocabulary(
                vocabulary.word(), vocabulary.translations(), vocabulary.article(), vocabulary.pluralForm());
        float[] embedding = aiEmbedding.embed(embeddingText);
        return saveWithEmbedding(vocabulary, normalizedWord, embedding, aiEmbedding.modelName());
    }

    /** Saves an already validated analysis candidate without generating its prepared embedding again. */
    @Transactional
    public Vocabulary createWithPreparedEmbedding(Vocabulary vocabulary, float[] embedding, String embeddingModel) {
        validate(vocabulary);
        validatePreparedEmbedding(embedding, embeddingModel);
        String normalizedWord = normalize(vocabulary.word());
        ensureUnique(vocabulary, normalizedWord);
        return saveWithEmbedding(vocabulary, normalizedWord, embedding, embeddingModel);
    }

    /** Saves an approved analysis candidate unless its language/word/type key already exists. */
    @Transactional
    public Optional<Vocabulary> createWithPreparedEmbeddingIfAbsent(
            Vocabulary vocabulary, float[] embedding, String embeddingModel) {
        validate(vocabulary);
        validatePreparedEmbedding(embedding, embeddingModel);
        String normalizedWord = normalize(vocabulary.word());
        Optional<Vocabulary> existing = vocabularyRepository.findByLanguageIdAndNormalizedWordAndWordTypeId(
                vocabulary.languageId(), normalizedWord, vocabulary.wordTypeId());
        if (existing.isPresent()) {
            return Optional.empty();
        }
        return Optional.of(saveWithEmbedding(vocabulary, normalizedWord, embedding, embeddingModel));
    }

    public long resolveWordTypeId(String wordTypeName) {
        String normalizedName = wordTypeName == null ? "" : wordTypeName.trim().toUpperCase(Locale.ROOT);
        String canonicalName = canonicalWordTypeName(normalizedName);
        if (canonicalName.isEmpty()) {
            throw new IllegalArgumentException("Word type must not be empty");
        }
        return wordTypeRepository.findIdByName(canonicalName)
                .orElseThrow(() -> new IllegalArgumentException("Unsupported word type: " + canonicalName));
    }

    private String canonicalWordTypeName(String value) {
        String candidate = value.replaceAll("[^A-Z]+", " ").trim();
        for (String type : List.of("NOUN", "VERB", "ADJECTIVE", "ADVERB", "EXPRESSION")) {
            if (candidate.equals(type) || candidate.equals(type + "S") || candidate.endsWith(" " + type)
                    || candidate.endsWith(" " + type + "S")) {
                return type;
            }
        }
        return candidate;
    }

    public String resolveWordTypeName(long wordTypeId) {
        return wordTypeRepository.findNameById(wordTypeId)
                .orElseThrow(() -> new IllegalArgumentException("Unsupported word type ID: " + wordTypeId));
    }

    public boolean exists(int languageId, String word, String wordTypeName) {
        String normalized = word == null ? "" : word.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        return vocabularyRepository.findByLanguageIdAndNormalizedWordAndWordTypeId(
                languageId, normalized, resolveWordTypeId(wordTypeName)).isPresent();
    }

    private Vocabulary saveWithEmbedding(
            Vocabulary vocabulary,
            String normalizedWord,
            float[] embedding,
            String embeddingModel) {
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
                requirePersistedId(saved), embedding, embeddingModel, Instant.now()));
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
        String embeddingText = KnowledgeEmbeddingText.forVocabulary(
                vocabulary.word(), vocabulary.translations(), vocabulary.article(), vocabulary.pluralForm());
        boolean embeddingChanged = !embeddingText.equals(KnowledgeEmbeddingText.forVocabulary(
                existing.word(), existing.translations(), existing.article(), existing.pluralForm()));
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

    public List<Vocabulary> findByFilters(int languageId, Long wordTypeId, Long analysisId, Integer lessonNumber,
            Instant createdAtFrom, Instant createdAtBefore, boolean recentFirst, Integer limit) {
        return vocabularyRepository.findByFilters(languageId, wordTypeId, analysisId, lessonNumber,
                createdAtFrom, createdAtBefore, recentFirst, limit);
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

    private void validatePreparedEmbedding(float[] embedding, String embeddingModel) {
        if (embedding == null || embedding.length == 0) {
            throw new IllegalArgumentException("Prepared vocabulary embedding must not be empty");
        }
        if (embeddingModel == null || embeddingModel.isBlank()) {
            throw new IllegalArgumentException("Prepared vocabulary embedding model must not be empty");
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

    private long requirePersistedId(Vocabulary vocabulary) {
        if (vocabulary.id() == null) {
            throw new IllegalStateException("Saved vocabulary did not have a generated ID");
        }
        return vocabulary.id();
    }
}
