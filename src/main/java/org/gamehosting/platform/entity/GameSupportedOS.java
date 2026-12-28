
package org.gamehosting.platform.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "game_supported_os")
@Getter
@Setter
public class GameSupportedOS {

    public enum OperatingSystem {
        Windows,
        Mac,
        Linux
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @Enumerated(EnumType.STRING)
    @Column(name = "operating_system", nullable = false, length = 20)
    private OperatingSystem operatingSystem;
}
