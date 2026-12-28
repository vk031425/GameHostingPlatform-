
package org.gamehosting.platform.dto.auth;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@AllArgsConstructor
public class AuthUserResponse {

    private UUID id;
    private String fullName;
    private String username;
    private String email;
    private String profilepic;
    private long gamesPlayed;
    private long reviewsPosted;
    private LocalDateTime createdAt;
}
