package com.fkhr.languagemate.infrastructure.persistence.knowledge.repository;

import com.fkhr.languagemate.infrastructure.persistence.entity.WordTypeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JpaWordTypeRepository extends JpaRepository<WordTypeEntity, Long> {

    Optional<WordTypeEntity> findByName(String name);
}
