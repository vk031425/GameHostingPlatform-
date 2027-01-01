
package org.gamehosting.platform.repository;

import org.gamehosting.platform.entity.Game;
import org.gamehosting.platform.repository.projection.DeveloperGameStats;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GameRepository extends JpaRepository<Game, UUID> {

    // Existing methods

    Optional<Game> findBySlug(String slug);

    boolean existsBySlug(String slug);

    List<Game> findByDeveloperId(UUID developerId);

    List<Game> findByStatus(String status);

    List<Game> findByIsFeaturedTrue();


    // Game routes

    // EntityGraph removed to prevent MultipleBagFetchException.
    // Lazy collections will be fetched separately inside the service transaction.
    Optional<Game> findBySlugAndStatus(String slug, String status);


    @Modifying
    @Query("""
        UPDATE Game g
        SET g.views = g.views + 1
        WHERE g.id = :gameId
    """)
    int incrementViews(@Param("gameId") UUID gameId);


    @Modifying
    @Query("""
        UPDATE Game g
        SET g.plays = g.plays + 1
        WHERE g.id = :gameId
    """)
    int incrementPlays(@Param("gameId") UUID gameId);


    @Modifying
    @Query("""
        UPDATE Game g
        SET g.downloads = g.downloads + 1
        WHERE g.id = :gameId
    """)
    int incrementDownloads(@Param("gameId") UUID gameId);


    @Modifying
    @Query("""
        UPDATE Game g
        SET g.favoritesCount = g.favoritesCount + :amount
        WHERE g.id = :gameId
    """)
    int updateFavoritesCount(
            @Param("gameId") UUID gameId,
            @Param("amount") long amount
    );


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT g
        FROM Game g
        WHERE g.id = :gameId
    """)
    Optional<Game> findByIdForRating(@Param("gameId") UUID gameId);


    @Query("""
    SELECT DISTINCT g
    FROM Game g
    LEFT JOIN g.categories c
    WHERE g.status = 'approved'
      AND (:category IS NULL OR c.category = :category)
      AND (
          :search = ''
          OR LOWER(g.title) LIKE LOWER(CONCAT('%', :search, '%'))
      )
""")
    Page<Game> searchApprovedGames(
            @Param("category") String category,
            @Param("search") String search,
            Pageable pageable
    );


    @Query("""
        SELECT
            COUNT(g) AS totalGames,
            COALESCE(SUM(g.views), 0) AS totalViews,
            COALESCE(SUM(g.plays), 0) AS totalPlays,
            COALESCE(SUM(g.downloads), 0) AS totalDownloads,
            COALESCE(SUM(g.revenue), 0) AS totalRevenue
        FROM Game g
        WHERE g.developer.id = :developerId
    """)
    DeveloperGameStats getDeveloperStats(
            @Param("developerId") UUID developerId
    );


    List<Game> findByDeveloperIdOrderByCreatedAtDesc(
            UUID developerId,
            Pageable pageable
    );


    List<Game> findTop4ByStatusAndIsFeaturedTrueOrderByCreatedAtDesc(
            String status
    );


    List<Game> findTop4ByStatusOrderByViewsDesc(
            String status
    );


    @Modifying
    @Query("""
        UPDATE Game g
        SET g.revenue = g.revenue + :amount
        WHERE g.id = :gameId
    """)
    int incrementRevenue(
            @Param("gameId") UUID gameId,
            @Param("amount") BigDecimal amount
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT g
    FROM Game g
    WHERE g.id = :gameId
""")
    Optional<Game> findByIdForUpdate(@Param("gameId") UUID gameId);
}
