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
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "document_analysis")
public class DocumentAnalysisEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    private DocumentEntity document;

    @Column(name = "page_start")
    private Integer pageStart;

    @Column(name = "page_end")
    private Integer pageEnd;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "lesson_numbers", columnDefinition = "integer[]")
    private List<Integer> lessonNumbers;

    @Column(name = "whole_document", nullable = false)
    private boolean wholeDocument;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected DocumentAnalysisEntity() {
    }

    public DocumentAnalysisEntity(
            Long id,
            DocumentEntity document,
            Integer pageStart,
            Integer pageEnd,
            List<Integer> lessonNumbers,
            boolean wholeDocument,
            Instant createdAt) {
        this.id = id;
        this.document = document;
        this.pageStart = pageStart;
        this.pageEnd = pageEnd;
        this.lessonNumbers = lessonNumbers;
        this.wholeDocument = wholeDocument;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public DocumentEntity getDocument() {
        return document;
    }

    public Integer getPageStart() {
        return pageStart;
    }

    public Integer getPageEnd() {
        return pageEnd;
    }

    public List<Integer> getLessonNumbers() {
        return lessonNumbers;
    }

    public boolean isWholeDocument() {
        return wholeDocument;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
