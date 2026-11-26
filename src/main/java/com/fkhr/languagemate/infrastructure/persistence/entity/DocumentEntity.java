package com.fkhr.languagemate.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

@Entity
@Table(name = "document")
public class DocumentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "drive_file_id", nullable = false, length = 255, unique = true)
    private String driveFileId;

    @Column(name = "name", nullable = false, length = 500)
    private String name;

    @Column(name = "mime_type", nullable = false, length = 255)
    private String mimeType;

    @Column(name = "web_view_link")
    private String webViewLink;

    @Column(name = "file_size")
    private Long fileSize;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected DocumentEntity() {
    }

    public DocumentEntity(
            Long id,
            String driveFileId,
            String name,
            String mimeType,
            String webViewLink,
            Long fileSize,
            Instant createdAt) {
        this.id = id;
        this.driveFileId = driveFileId;
        this.name = name;
        this.mimeType = mimeType;
        this.webViewLink = webViewLink;
        this.fileSize = fileSize;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getDriveFileId() {
        return driveFileId;
    }

    public String getName() {
        return name;
    }

    public String getMimeType() {
        return mimeType;
    }

    public String getWebViewLink() {
        return webViewLink;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
