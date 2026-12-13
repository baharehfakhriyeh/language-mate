package com.fkhr.languagemate.infrastructure.persistence.knowledge.adapter;

import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaWordTypeRepository;
import com.fkhr.languagemate.knowledge.repository.WordTypeRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class WordTypeRepositoryAdapter implements WordTypeRepository {

    private final JpaWordTypeRepository repository;

    public WordTypeRepositoryAdapter(JpaWordTypeRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Long> findIdByName(String name) {
        return repository.findByName(name).map(entity -> entity.getId());
    }

    @Override
    public Optional<String> findNameById(long id) {
        return repository.findById(id).map(entity -> entity.getName());
    }
}
