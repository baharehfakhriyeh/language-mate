package com.fkhr.languagemate.document.management.repository;

import com.fkhr.languagemate.document.management.model.Document;

import java.util.Optional;

public interface DocumentRepository {

    Optional<Document> findById(long id);

    Optional<Document> findByDriveFileId(String driveFileId);

    Document save(Document document);

    void deleteById(long id);
}
