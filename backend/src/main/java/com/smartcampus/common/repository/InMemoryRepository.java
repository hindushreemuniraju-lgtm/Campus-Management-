package com.smartcampus.common.repository;

import java.util.List;
import java.util.Optional;

/**
 * Educational generic repository contract demonstrating type parameters and {@link Optional}.
 * Production persistence will use Spring Data JPA repositories in Phase 3.
 *
 * @param <T>  domain entity type
 * @param <ID> identifier type
 */
public interface InMemoryRepository<T, ID> {

    T save(ID id, T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    boolean existsById(ID id);
}
