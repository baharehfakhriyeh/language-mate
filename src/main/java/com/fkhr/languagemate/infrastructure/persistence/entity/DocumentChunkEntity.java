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
import org.hibernate.annotations.Array;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "document_chunk", uniqueConstraints = @UniqueConstraint(
        name = "uq_document_chunk_analysis_chunk_index",
        columnNames = {"analysis_id", "chunk_index"}))
public class DocumentChunkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_id", nullable = false)
    private DocumentAnalysisEntity analysis;

    @Column(name = "content", nullable = false, columnDefinition = "text")
    private String content;

    @JdbcTypeCode(SqlTypes.VECTOR)
    @Array(length = 3072)
    @Column(name = "embedding", nullable = false, columnDefinition = "vector(3072)")
    private float[] embedding;

    @Column(name = "embedding_model", nullable = false, length = 100)
    private String embeddingModel;

    @Column(name = "chunk_index", nullable = false)
    private int chunkIndex;

    @Column(name = "page_number")
    private Integer pageNumber;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "lesson_numbers", columnDefinition = "integer[]")
    private List<Integer> lessonNumbers;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected DocumentChunkEntity() {
    }

    public DocumentChunkEntity(
            Long id,
            DocumentAnalysisEntity analysis,
            String content,
            float[] embedding,
            String embeddingModel,
            int chunkIndex,
            Integer pageNumber,
            List<Integer> lessonNumbers,
            Instant createdAt) {
        this.id = id;
        this.analysis = analysis;
        this.content = content;
        this.embedding = embedding;
        this.embeddingModel = embeddingModel;
        this.chunkIndex = chunkIndex;
        this.pageNumber = pageNumber;
        this.lessonNumbers = lessonNumbers;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public DocumentAnalysisEntity getAnalysis() {
        return analysis;
    }

    public String getContent() {
        return content;
    }

    public float[] getEmbedding() {
        return embedding;
    }

    public String getEmbeddingModel() {
        return embeddingModel;
    }

    public int getChunkIndex() {
        return chunkIndex;
    }

    public Integer getPageNumber() {
        return pageNumber;
    }

    public List<Integer> getLessonNumbers() {
        return lessonNumbers;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
