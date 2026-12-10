package com.fkhr.languagemate.knowledge;

import com.fkhr.languagemate.integration.ai.AiEmbedding;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.GrammarEmbedding;
import com.fkhr.languagemate.knowledge.repository.GrammarEmbeddingRepository;
import com.fkhr.languagemate.knowledge.repository.GrammarRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class GrammarManagement {

    private final GrammarRepository grammarRepository;
    private final GrammarEmbeddingRepository embeddingRepository;
    private final AiEmbedding aiEmbedding;

    public GrammarManagement(
            GrammarRepository grammarRepository,
            GrammarEmbeddingRepository embeddingRepository,
            AiEmbedding aiEmbedding) {
        this.grammarRepository = Objects.requireNonNull(grammarRepository);
        this.embeddingRepository = Objects.requireNonNull(embeddingRepository);
        this.aiEmbedding = Objects.requireNonNull(aiEmbedding);
    }

    @Transactional
    public Grammar create(Grammar grammar) {
        validate(grammar);
        String normalizedTitle = normalize(grammar.title());
        ensureUnique(grammar, normalizedTitle);
        String embeddingText = KnowledgeEmbeddingText.forGrammar(grammar.title(), grammar.explanation());
        float[] embedding = aiEmbedding.embed(embeddingText);
        return saveWithEmbedding(grammar, normalizedTitle, embedding, aiEmbedding.modelName());
    }

    /** Saves an already prepared grammar embedding without invoking the embedding provider again. */
    @Transactional
    public Grammar createWithPreparedEmbedding(Grammar grammar, float[] embedding, String embeddingModel) {
        validate(grammar);
        if (embedding == null || embedding.length == 0) {
            throw new IllegalArgumentException("Prepared grammar embedding must not be empty");
        }
        if (embeddingModel == null || embeddingModel.isBlank()) {
            throw new IllegalArgumentException("Prepared grammar embedding model must not be empty");
        }
        String normalizedTitle = normalize(grammar.title());
        ensureUnique(grammar, normalizedTitle);
        return saveWithEmbedding(grammar, normalizedTitle, embedding, embeddingModel);
    }

    /** Saves an approved analysis candidate unless its language/title key already exists. */
    @Transactional
    public Optional<Grammar> createWithPreparedEmbeddingIfAbsent(
            Grammar grammar, float[] embedding, String embeddingModel) {
        validate(grammar);
        if (embedding == null || embedding.length == 0) {
            throw new IllegalArgumentException("Prepared grammar embedding must not be empty");
        }
        if (embeddingModel == null || embeddingModel.isBlank()) {
            throw new IllegalArgumentException("Prepared grammar embedding model must not be empty");
        }
        String normalizedTitle = normalize(grammar.title());
        if (grammarRepository.findByLanguageIdAndNormalizedTitle(grammar.languageId(), normalizedTitle).isPresent()) {
            return Optional.empty();
        }
        return Optional.of(saveWithEmbedding(grammar, normalizedTitle, embedding, embeddingModel));
    }

    private Grammar saveWithEmbedding(
            Grammar grammar,
            String normalizedTitle,
            float[] embedding,
            String embeddingModel) {
        Instant now = Instant.now();
        Grammar toSave = new Grammar(
                null,
                grammar.languageId(),
                grammar.analysisId(),
                grammar.title(),
                normalizedTitle,
                grammar.explanation(),
                now,
                now);
        Grammar saved = grammarRepository.save(toSave);
        embeddingRepository.save(new GrammarEmbedding(
                requirePersistedId(saved), embedding, embeddingModel, Instant.now()));
        return saved;
    }

    @Transactional
    public Grammar update(Grammar grammar) {
        validate(grammar);
        if (grammar.id() == null) {
            throw new IllegalArgumentException("Grammar ID is required for update");
        }
        Grammar existing = grammarRepository.findById(grammar.id())
                .orElseThrow(() -> new IllegalArgumentException("Grammar not found: " + grammar.id()));
        String normalizedTitle = normalize(grammar.title());
        ensureUnique(grammar, normalizedTitle);
        String embeddingText = KnowledgeEmbeddingText.forGrammar(grammar.title(), grammar.explanation());
        boolean embeddingChanged = !embeddingText.equals(
                KnowledgeEmbeddingText.forGrammar(existing.title(), existing.explanation()));
        boolean embeddingMissing = embeddingRepository.findByGrammarId(existing.id()).isEmpty();
        float[] embedding = embeddingChanged || embeddingMissing ? aiEmbedding.embed(embeddingText) : null;
        Grammar toSave = new Grammar(
                existing.id(),
                grammar.languageId(),
                grammar.analysisId(),
                grammar.title(),
                normalizedTitle,
                grammar.explanation(),
                existing.createdAt(),
                Instant.now());
        Grammar saved = grammarRepository.save(toSave);
        if (embedding != null) {
            embeddingRepository.save(new GrammarEmbedding(
                    saved.id(), embedding, aiEmbedding.modelName(), Instant.now()));
        }
        return saved;
    }

    public List<Grammar> findByFilters(int languageId, Long analysisId, Integer lessonNumber) {
        return grammarRepository.findByFilters(languageId, analysisId, lessonNumber);
    }

    public void delete(long id) {
        grammarRepository.deleteById(id);
    }

    private void validate(Grammar grammar) {
        Objects.requireNonNull(grammar, "Grammar must not be null");
        if (grammar.languageId() <= 0) {
            throw new IllegalArgumentException("Language ID must be positive");
        }
        if (grammar.title() == null || normalize(grammar.title()).isEmpty()) {
            throw new IllegalArgumentException("Grammar title must not be empty");
        }
        if (grammar.explanation() == null || grammar.explanation().isBlank()) {
            throw new IllegalArgumentException("Grammar explanation must not be empty");
        }
    }

    private void ensureUnique(Grammar grammar, String normalizedTitle) {
        grammarRepository.findByLanguageIdAndNormalizedTitle(grammar.languageId(), normalizedTitle)
                .filter(existing -> !Objects.equals(existing.id(), grammar.id()))
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("Grammar already exists for the language and title");
                });
    }

    private String normalize(String title) {
        return title == null ? "" : title.trim().replaceAll("\\s+", " ").toLowerCase(java.util.Locale.ROOT);
    }

    private long requirePersistedId(Grammar grammar) {
        if (grammar.id() == null) {
            throw new IllegalStateException("Saved grammar did not have a generated ID");
        }
        return grammar.id();
    }
}
