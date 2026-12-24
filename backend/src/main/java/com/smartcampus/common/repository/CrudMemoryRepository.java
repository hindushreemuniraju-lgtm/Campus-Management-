package com.smartcampus.common.repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-unsafe in-memory repository for Phase 2 learning and unit tests only.
 * Not intended for production persistence.
 */
public class CrudMemoryRepository<T, ID> implements InMemoryRepository<T, ID> {

    private final Map<ID, T> store = new LinkedHashMap<>();

    @Override
    public T save(ID id, T entity) {
        Objects.requireNonNull(id, "ID must not be null");
        Objects.requireNonNull(entity, "Entity must not be null");
        store.put(id, entity);
        return entity;
    }

    @Override
    public Optional<T> findById(ID id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<T> findAll() {
        return List.copyOf(store.values());
    }

    @Override
    public boolean existsById(ID id) {
        return id != null && store.containsKey(id);
    }
}
