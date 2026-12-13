package com.fkhr.languagemate.knowledge.repository;

import java.util.Optional;

/** Persistence contract for resolving the seeded vocabulary word types. */
public interface WordTypeRepository {

    Optional<Long> findIdByName(String name);

    Optional<String> findNameById(long id);
}
