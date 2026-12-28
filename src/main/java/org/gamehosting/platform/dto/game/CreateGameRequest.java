package org.gamehosting.platform.dto.game;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
public class CreateGameRequest {

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    @Size(max = 200, message = "Short description cannot exceed 200 characters")
    private String shortDescription;

    private List<String> categories;

    private String trailerUrl;

    @NotBlank(message = "Distribution type is required")
    private String distributionType;

    private List<String> supportedOS;

    private String systemRequirements;

    private Boolean isPremium = false;

    @DecimalMin(value = "0.0", message = "Price cannot be negative")
    private BigDecimal price = BigDecimal.ZERO;

    @NotBlank(message = "Version is required")
    private String version;
}