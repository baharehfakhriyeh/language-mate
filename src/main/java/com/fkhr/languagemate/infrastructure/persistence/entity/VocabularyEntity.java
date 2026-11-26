package com.fkhr.languagemate.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "vocabulary", uniqueConstraints = @UniqueConstraint(
        name = "uq_vocabulary_language_normalized_word_word_type",
        columnNames = {"language_id", "normalized_word", "word_type_id"}))
public class VocabularyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "language_id", nullable = false)
    private LanguageEntity language;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "word_type_id", nullable = false)
    private WordTypeEntity wordType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analysis_id")
    private DocumentAnalysisEntity analysis;

    @Column(name = "word", nullable = false, length = 255)
    private String word;

    @Column(name = "normalized_word", nullable = false, length = 255)
    private String normalizedWord;

    @Column(name = "article", length = 10)
    private String article;

    @Column(name = "plural_form", length = 255)
    private String pluralForm;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "translations", nullable = false, columnDefinition = "text[]")
    private List<String> translations;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "examples", nullable = false, columnDefinition = "text[]")
    private List<String> examples;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected VocabularyEntity() {
    }

    public VocabularyEntity(
            Long id,
            LanguageEntity language,
            WordTypeEntity wordType,
            DocumentAnalysisEntity analysis,
            String word,
            String normalizedWord,
            String article,
            String pluralForm,
            List<String> translations,
            List<String> examples,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.language = language;
        this.wordType = wordType;
        this.analysis = analysis;
        this.word = word;
        this.normalizedWord = normalizedWord;
        this.article = article;
        this.pluralForm = pluralForm;
        this.translations = translations;
        this.examples = examples;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public Long getId() {
        return id;
    }

    public LanguageEntity getLanguage() {
        return language;
    }

    public WordTypeEntity getWordType() {
        return wordType;
    }

    public DocumentAnalysisEntity getAnalysis() {
        return analysis;
    }

    public String getWord() {
        return word;
    }

    public String getNormalizedWord() {
        return normalizedWord;
    }

    public String getArticle() {
        return article;
    }

    public String getPluralForm() {
        return pluralForm;
    }

    public List<String> getTranslations() {
        return translations;
    }

    public List<String> getExamples() {
        return examples;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
