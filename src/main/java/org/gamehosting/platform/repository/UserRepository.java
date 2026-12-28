
package org.gamehosting.platform.repository;

import org.gamehosting.platform.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    Optional<User> findByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);
    @Modifying
    @Query("""
    UPDATE User u
    SET u.gamesPlayed = u.gamesPlayed + 1
    WHERE u.id = :userId
""")
    int incrementGamesPlayed(@Param("userId") UUID userId);

    @Modifying
    @Query("""
    UPDATE User u
    SET u.reviewsPosted = u.reviewsPosted + 1
    WHERE u.id = :userId
""")
    int incrementReviewsPosted(@Param("userId") UUID userId);
}
