package com.fkhr.languagemate.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Array;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "grammar_embedding")
public class GrammarEmbeddingEntity {

    @Id
    @Column(name = "grammar_id", nullable = false)
    private Long grammarId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grammar_id", nullable = false)
    private GrammarEntity grammar;

    @JdbcTypeCode(SqlTypes.VECTOR)
    @Array(length = 3072)
    @Column(name = "embedding", nullable = false, columnDefinition = "vector(3072)")
    private float[] embedding;

    @Column(name = "embedding_model", nullable = false, length = 100)
    private String embeddingModel;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected GrammarEmbeddingEntity() {
    }

    public GrammarEmbeddingEntity(
            Long grammarId,
            GrammarEntity grammar,
            float[] embedding,
            String embeddingModel,
            Instant createdAt) {
        this.grammarId = grammarId;
        this.grammar = grammar;
        this.embedding = embedding;
        this.embeddingModel = embeddingModel;
        this.createdAt = createdAt;
    }

    public Long getGrammarId() {
        return grammarId;
    }

    public GrammarEntity getGrammar() {
        return grammar;
    }

    public float[] getEmbedding() {
        return embedding;
    }

    public String getEmbeddingModel() {
        return embeddingModel;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void updateEmbedding(float[] embedding, String embeddingModel) {
        this.embedding = embedding;
        this.embeddingModel = embeddingModel;
    }
}
