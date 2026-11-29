package com.fkhr.languagemate.knowledge;

import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.knowledge.repository.VocabularyRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
public class VocabularyManagement {

    private final VocabularyRepository vocabularyRepository;

    public VocabularyManagement(VocabularyRepository vocabularyRepository) {
        this.vocabularyRepository = Objects.requireNonNull(vocabularyRepository);
    }

    public Vocabulary create(Vocabulary vocabulary) {
        validate(vocabulary);
        String normalizedWord = normalize(vocabulary.word());
        ensureUnique(vocabulary, normalizedWord);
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
        return vocabularyRepository.save(toSave);
    }

    public Vocabulary update(Vocabulary vocabulary) {
        validate(vocabulary);
        if (vocabulary.id() == null) {
            throw new IllegalArgumentException("Vocabulary ID is required for update");
        }
        Vocabulary existing = vocabularyRepository.findById(vocabulary.id())
                .orElseThrow(() -> new IllegalArgumentException("Vocabulary not found: " + vocabulary.id()));
        String normalizedWord = normalize(vocabulary.word());
        ensureUnique(vocabulary, normalizedWord);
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
        return vocabularyRepository.save(toSave);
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
}
