
package org.gamehosting.platform.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "game_user_ratings",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_game_user_rating",
                        columnNames = {"game_id", "user_id"}
                )
        }
)
@Getter
@Setter
public class GameUserRating {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private short rating;
}
