
package org.gamehosting.platform.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import lombok.RequiredArgsConstructor;

import org.gamehosting.platform.dto.user.DeleteAccountRequest;
import org.gamehosting.platform.entity.Game;
import org.gamehosting.platform.entity.User;
import org.gamehosting.platform.repository.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccountDeletionService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EntityManager entityManager;

    @Transactional
    public void deleteAccount(
            UUID userId,
            DeleteAccountRequest request
    ) {

        User user = userRepository.findById(userId)
                .orElseThrow(AuthService.UserNotFoundException::new);

        // 1. Verify the current password.
        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPassword()
        )) {
            throw new IllegalArgumentException(
                    "Incorrect password"
            );
        }

        // 2. Find games whose ratings must be recalculated.
        List<UUID> affectedGameIds = entityManager.createQuery(
                        """
                        SELECT DISTINCT rating.game.id
                        FROM GameUserRating rating
                        WHERE rating.user.id = :userId
                        """,
                        UUID.class
                )
                .setParameter("userId", userId)
                .getResultList();

        // 3. Remove likes and reports submitted by this user.
        entityManager.createQuery(
                        """
                        DELETE FROM CommentLike cl
                        WHERE cl.user.id = :userId
                        """
                )
                .setParameter("userId", userId)
                .executeUpdate();

        entityManager.createQuery(
                        """
                        DELETE FROM CommentReport cr
                        WHERE cr.user.id = :userId
                        """
                )
                .setParameter("userId", userId)
                .executeUpdate();

        // 4. Preserve comments but remove their original content.
        entityManager.createQuery(
                        """
                        UPDATE Comment c
                        SET c.content = :content,
                            c.isDeleted = true,
                            c.isEdited = true,
                            c.updatedAt = CURRENT_TIMESTAMP
                        WHERE c.user.id = :userId
                        """
                )
                .setParameter("content", "This comment has been removed.")
                .setParameter("userId", userId)
                .executeUpdate();

        // 5. Delete this user's game ratings.
        entityManager.createQuery(
                        """
                        DELETE FROM GameUserRating rating
                        WHERE rating.user.id = :userId
                        """
                )
                .setParameter("userId", userId)
                .executeUpdate();

        // 6. Recalculate affected game ratings.
        for (UUID gameId : affectedGameIds) {

            Number average = (Number) entityManager.createQuery(
                            """
                            SELECT AVG(rating.rating)
                            FROM GameUserRating rating
                            WHERE rating.game.id = :gameId
                            """
                    )
                    .setParameter("gameId", gameId)
                    .getSingleResult();

            BigDecimal newRating = average == null
                    ? BigDecimal.ZERO
                    : BigDecimal.valueOf(average.doubleValue())
                    .setScale(1, RoundingMode.HALF_UP);

            Game game = entityManager.find(Game.class, gameId);

            if (game != null) {
                game.setRating(newRating);
            }
        }

        // 7. Remove all user game collection entries.
        entityManager.createQuery(
                        """
                        DELETE FROM UserGameCollection collection
                        WHERE collection.user.id = :userId
                        """
                )
                .setParameter("userId", userId)
                .executeUpdate();

        // 8. Anonymize the user account.
        String anonymousUsername =
                "deleted_" + userId.toString()
                        .replace("-", "")
                        .substring(0, 12);

        String anonymousEmail =
                "deleted+" + userId + "@deleted.invalid";

        user.setFullName("Deleted User");
        user.setUsername(anonymousUsername);
        user.setEmail(anonymousEmail);

        // Replace the old password with an unusable random password.
        user.setPassword(
                passwordEncoder.encode(UUID.randomUUID().toString())
        );

        user.setProfilePicture(null);
        user.setVerified(false);
        user.setBlocked(true);
    }
}
