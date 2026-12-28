package org.gamehosting.platform.repository;

import org.gamehosting.platform.entity.GameUserRating;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface GameUserRatingRepository
        extends JpaRepository<GameUserRating, Long> {

    Optional<GameUserRating> findByGame_IdAndUser_Id(
            UUID gameId,
            UUID userId
    );

    boolean existsByGame_IdAndUser_Id(UUID gameId, UUID userId);

    @Query("""
        SELECT AVG(r.rating)
        FROM GameUserRating r
        WHERE r.game.id = :gameId
    """)
    Double calculateAverageRating(@Param("gameId") UUID gameId);

    @Query("""
    SELECT AVG(r.rating)
    FROM GameUserRating r
    WHERE r.game.developer.id = :developerId
""")
    Double calculateDeveloperAverageRating(
            @Param("developerId") UUID developerId
    );
}