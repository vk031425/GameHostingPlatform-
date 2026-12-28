
package org.gamehosting.platform.dto.game;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@AllArgsConstructor
public class GameSummaryResponse {

    private UUID id;
    private String slug;
    private String title;
    private String thumbnailUrl;
    private BigDecimal rating;
    private long views;
    @JsonProperty("isPremium")
    private boolean isPremium;
}
