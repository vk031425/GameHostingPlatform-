
package org.gamehosting.platform.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "games")
@Getter
@Setter
public class Game {

    @Id
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // Basic information

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, unique = true)
    private String slug;

    @Column(nullable = false, length = 5000)
    private String description = "";

    @Column(name = "short_description", length = 200)
    private String shortDescription;

    // Media

    @Column(name = "thumbnail_url", columnDefinition = "TEXT")
    private String thumbnailUrl;

    @Column(name = "trailer_url", columnDefinition = "TEXT")
    private String trailerUrl;

    // Developer

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "developer_id", nullable = false)
    private User developer;

    // Distribution

    @Column(name = "distribution_type", nullable = false, length = 20)
    private String distributionType;

    @Column(name = "build_file_key", columnDefinition = "TEXT")
    private String buildFileKey;

    @Column(name = "build_file_size")
    private Long buildFileSize;

    @Column(name = "build_uploaded_at")
    private LocalDateTime buildUploadedAt;

    @Column(nullable = false, length = 100)
    private String version;

    @Column(name = "web_entry", columnDefinition = "TEXT")
    private String webEntry;

    @Column(name = "system_requirements", columnDefinition = "TEXT")
    private String systemRequirements;

    // Monetization

    @Column(name = "is_premium", nullable = false)
    private boolean isPremium = false;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price = BigDecimal.ZERO;

    // Statistics

    @Column(nullable = false)
    private long views = 0;

    @Column(nullable = false, precision = 2, scale = 1)
    private BigDecimal rating = BigDecimal.ZERO;

    @Column(nullable = false)
    private long plays = 0;

    @Column(nullable = false)
    private long downloads = 0;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal revenue = BigDecimal.ZERO;

    @Column(name = "favorites_count", nullable = false)
    private long favoritesCount = 0;

    // Moderation

    @Column(nullable = false, length = 20)
    private String status = "pending";

    @Column(name = "is_featured", nullable = false)
    private boolean isFeatured = false;

    @Column(name = "is_trending", nullable = false)
    private boolean isTrending = false;

    // Relationships

    @OneToMany(
            mappedBy = "game",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<GameCategory> categories = new ArrayList<>();

    @OneToMany(
            mappedBy = "game",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @OrderBy("displayOrder ASC")
    private List<GameScreenshot> screenshots = new ArrayList<>();

    @OneToMany(
            mappedBy = "game",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<GameSupportedOS> supportedOS = new ArrayList<>();

    @OneToMany(
            mappedBy = "game",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<GameUserRating> userRatings = new ArrayList<>();

    // Timestamps

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
