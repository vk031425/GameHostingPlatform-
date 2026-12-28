
package org.gamehosting.platform.repository;

import org.gamehosting.platform.entity.UserGameCollection;
import org.gamehosting.platform.entity.UserGameCollection.CollectionType;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface UserGameCollectionRepository
        extends JpaRepository<UserGameCollection, Long> {

    List<UserGameCollection>
    findByUser_IdAndCollectionTypeAndGame_StatusOrderByGame_CreatedAtDesc(
            java.util.UUID userId,
            CollectionType collectionType,
            String status
    );


    void deleteByUser_IdAndGame_IdAndCollectionType(
            UUID userId,
            UUID gameId,
            CollectionType collectionType
    );

    boolean existsByUser_IdAndGame_IdAndCollectionType(
            UUID userId,
            UUID gameId,
            CollectionType collectionType
    );


    long countByUser_IdAndCollectionType(
            UUID userId,
            CollectionType collectionType
    );

    List<UserGameCollection>
    findByUser_IdAndCollectionTypeAndGame_Status(
            UUID userId,
            CollectionType collectionType,
            String status,
            org.springframework.data.domain.Pageable pageable
    );

    List<UserGameCollection> findByUser_IdAndCollectionType(
            UUID userId,
            CollectionType collectionType
    );

}
