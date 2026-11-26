package com.fkhr.languagemate.document.management.model;

import java.time.Instant;

public record Document(
        Long id,
        String driveFileId,
        String name,
        String mimeType,
        String webViewLink,
        Long fileSize,
        Instant createdAt) {
}
