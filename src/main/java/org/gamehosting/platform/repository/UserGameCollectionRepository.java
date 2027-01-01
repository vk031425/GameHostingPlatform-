
package org.gamehosting.platform.repository;

import org.gamehosting.platform.entity.UserGameCollection;
import org.gamehosting.platform.entity.UserGameCollection.CollectionType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface UserGameCollectionRepository
        extends JpaRepository<UserGameCollection, Long> {

    // Find collections containing games with the specified status,
    // ordered by game creation date.
    List<UserGameCollection>
    findByUser_IdAndCollectionTypeAndGame_StatusOrderByGame_CreatedAtDesc(
            UUID userId,
            CollectionType collectionType,
            String status
    );

    // Delete a specific game from a user's collection.
    void deleteByUser_IdAndGame_IdAndCollectionType(
            UUID userId,
            UUID gameId,
            CollectionType collectionType
    );

    // Check whether a game already exists in a user's collection.
    boolean existsByUser_IdAndGame_IdAndCollectionType(
            UUID userId,
            UUID gameId,
            CollectionType collectionType
    );

    // Count all collection records, including legacy records.
    long countByUser_IdAndCollectionType(
            UUID userId,
            CollectionType collectionType
    );

    // Find collections containing games with the specified status,
    // using pagination.
    List<UserGameCollection>
    findByUser_IdAndCollectionTypeAndGame_Status(
            UUID userId,
            CollectionType collectionType,
            String status,
            org.springframework.data.domain.Pageable pageable
    );

    // Find all collection records for a user and collection type.
    List<UserGameCollection> findByUser_IdAndCollectionType(
            UUID userId,
            CollectionType collectionType
    );

    // Return only valid PostgreSQL game IDs.
    // Legacy records with NULL game_id are excluded.
    @Query("""
        SELECT collection.game.id
        FROM UserGameCollection collection
        WHERE collection.user.id = :userId
          AND collection.collectionType = :collectionType
          AND collection.game IS NOT NULL
        ORDER BY collection.displayOrder ASC, collection.id DESC
    """)
    List<UUID> findGameIdsByUserIdAndCollectionType(
            @Param("userId") UUID userId,
            @Param("collectionType") CollectionType collectionType
    );

    // Return collection records with their associated games.
    // JOIN FETCH automatically excludes records without a linked game.
    @Query("""
        SELECT collection
        FROM UserGameCollection collection
        JOIN FETCH collection.game game
        WHERE collection.user.id = :userId
          AND collection.collectionType = :collectionType
        ORDER BY collection.displayOrder ASC, collection.id DESC
    """)
    List<UserGameCollection> findValidCollections(
            @Param("userId") UUID userId,
            @Param("collectionType") CollectionType collectionType
    );

    // Count only collections linked to approved PostgreSQL games.
    @Query("""
        SELECT COUNT(collection)
        FROM UserGameCollection collection
        JOIN collection.game game
        WHERE collection.user.id = :userId
          AND collection.collectionType = :collectionType
          AND game.status = 'approved'
    """)
    long countValidGamesByUserAndType(
            @Param("userId") UUID userId,
            @Param("collectionType") CollectionType collectionType
    );

    long countByGame_IdAndCollectionType(
            UUID gameId,
            CollectionType collectionType
    );
}
