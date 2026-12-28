
package org.gamehosting.platform.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "user_game_collections",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_user_game_collection_type",
                        columnNames = {
                                "user_id",
                                "game_id",
                                "collection_type"
                        }
                )
        }
)
@Getter
@Setter
public class UserGameCollection {

    public enum CollectionType {
        RECENTLY_PLAYED,
        PURCHASED,
        FAVORITE,
        WISHLIST
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Nullable when the original game no longer exists.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id")
    private Game game;

    // Original MongoDB Game ObjectId.
    @Column(name = "legacy_game_id", length = 24)
    private String legacyGameId;

    @Enumerated(EnumType.STRING)
    @Column(name = "collection_type", nullable = false, length = 30)
    private CollectionType collectionType;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;
}
