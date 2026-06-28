package com.stockpilot.repository;

import java.util.List;
import java.util.Optional;

/**
 * Generic repository interface for database CRUD operations.
 *
 * @param <T>  the entity type
 * @param <ID> the entity identifier type
 */
public interface Repository<T, ID> {
    
    /**
     * Saves a new entity to the database.
     *
     * @param entity the entity to save
     * @return the saved entity, usually containing the auto-generated ID
     */
    T save(T entity);

    /**
     * Finds an entity by its identifier.
     *
     * @param id the identifier of the entity
     * @return an Optional containing the found entity, or empty if none found
     */
    Optional<T> findById(ID id);

    /**
     * Retrieves all entities.
     *
     * @return a List of all entities
     */
    List<T> findAll();

    /**
     * Updates an existing entity in the database.
     *
     * @param entity the entity with updated values
     * @return the updated entity
     */
    T update(T entity);

    /**
     * Deletes an entity by its identifier.
     *
     * @param id the identifier of the entity to delete
     */
    void deleteById(ID id);
}
