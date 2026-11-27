package com.fkhr.languagemate.infrastructure.persistence.document.repository;

import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JpaDocumentRepository extends JpaRepository<DocumentEntity, Long> {

    Optional<DocumentEntity> findByDriveFileId(String driveFileId);
}
