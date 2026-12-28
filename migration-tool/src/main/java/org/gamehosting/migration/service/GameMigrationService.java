
package org.gamehosting.migration.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.gamehosting.migration.mapper.IdMappingService;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class GameMigrationService {

    private static final Set<String> DISTRIBUTION_TYPES =
            Set.of("browser", "download");

    private static final Set<String> GAME_STATUSES =
            Set.of("pending", "approved", "rejected");

    private static final Set<String> SUPPORTED_OS =
            Set.of("Windows", "Mac", "Linux");

    private final IdMappingService idMappingService;

    public GameMigrationService(IdMappingService idMappingService) {
        this.idMappingService = idMappingService;
    }

    // ==========================================
    // GAME VALIDATION
    // ==========================================

    public void validateGames(List<JsonNode> games) {

        if (games == null || games.isEmpty()) {
            throw new IllegalArgumentException(
                    "Games collection is empty or missing."
            );
        }

        Set<String> slugs = new HashSet<>();

        int validCount = 0;
        int totalCategories = 0;
        int totalScreenshots = 0;
        int totalSupportedOS = 0;
        int totalUserRatings = 0;

        for (JsonNode game : games) {

            String mongoId =
                    idMappingService.extractObjectId(game.get("_id"));

            UUID postgresId =
                    idMappingService.getUuid("games", mongoId);

            if (postgresId == null) {
                throw new IllegalArgumentException(
                        "UUID mapping not found for game: " + mongoId
                );
            }

            // ----------------------------------
            // Basic information
            // ----------------------------------

            String title = requiredText(game, "title");
            String slug = requiredText(game, "slug");
            String description = optionalText(game, "description", "");
            String shortDescription =
                    optionalText(game, "shortDescription", "");

            checkMaxLength(title, 255, "title", mongoId);
            checkMaxLength(slug, 255, "slug", mongoId);
            checkMaxLength(description, 5000, "description", mongoId);
            checkMaxLength(shortDescription, 200,
                    "shortDescription", mongoId);

            if (!slugs.add(slug)) {
                throw new IllegalArgumentException(
                        "Duplicate game slug: " + slug
                );
            }

            // ----------------------------------
            // Developer reference
            // ----------------------------------

            String developerMongoId =
                    idMappingService.extractObjectId(
                            game.get("developer")
                    );

            UUID developerPostgresId =
                    idMappingService.getUuid(
                            "users",
                            developerMongoId
                    );

            if (developerPostgresId == null) {
                throw new IllegalArgumentException(
                        "Developer user mapping not found. Game: "
                                + mongoId
                                + ", Developer: "
                                + developerMongoId
                );
            }

            // ----------------------------------
            // Distribution
            // ----------------------------------

            String distributionType =
                    requiredText(game, "distributionType");

            if (!DISTRIBUTION_TYPES.contains(distributionType)) {
                throw new IllegalArgumentException(
                        "Invalid distributionType for game: " + mongoId
                );
            }

            String version = requiredText(game, "version");
            checkMaxLength(version, 100, "version", mongoId);

            // ----------------------------------
            // Build information
            // ----------------------------------

            JsonNode build = game.get("build");

            if (build != null && !build.isNull()) {

                if (!build.isObject()) {
                    throw new IllegalArgumentException(
                            "Invalid build object for game: " + mongoId
                    );
                }

                validateOptionalText(build, "fileKey", mongoId);

                JsonNode fileSize = build.get("fileSize");

                if (fileSize != null && !fileSize.isNull()) {

                    if (!fileSize.isNumber()
                            || !fileSize.canConvertToLong()
                            || fileSize.asLong() < 0) {

                        throw new IllegalArgumentException(
                                "Invalid build fileSize for game: " + mongoId
                        );
                    }
                }

                JsonNode uploadedAt = build.get("uploadedAt");

                if (uploadedAt != null && !uploadedAt.isNull()) {
                    parseDate(uploadedAt);
                }
            }

            // ----------------------------------
            // Optional media and web fields
            // ----------------------------------

            validateOptionalText(game, "thumbnailUrl", mongoId);
            validateOptionalText(game, "trailerUrl", mongoId);
            validateOptionalText(game, "webEntry", mongoId);
            validateOptionalText(game, "systemRequirements", mongoId);

            // ----------------------------------
            // Categories
            // ----------------------------------

            JsonNode categories = game.get("categories");

            if (categories != null && !categories.isNull()) {

                if (!categories.isArray()) {
                    throw new IllegalArgumentException(
                            "Categories must be an array for game: " + mongoId
                    );
                }

                Set<String> gameCategories = new HashSet<>();

                for (JsonNode category : categories) {

                    if (!category.isTextual()
                            || category.asText().isBlank()) {
                        throw new IllegalArgumentException(
                                "Invalid category for game: " + mongoId
                        );
                    }

                    String categoryName = category.asText().trim();

                    checkMaxLength(
                            categoryName, 100, "category", mongoId
                    );

                    if (!gameCategories.add(categoryName)) {
                        throw new IllegalArgumentException(
                                "Duplicate category '" + categoryName
                                        + "' in game: " + mongoId
                        );
                    }

                    totalCategories++;
                }
            }

            // ----------------------------------
            // Screenshots
            // ----------------------------------

            JsonNode screenshots = game.get("screenshots");

            if (screenshots != null && !screenshots.isNull()) {

                if (!screenshots.isArray()) {
                    throw new IllegalArgumentException(
                            "Screenshots must be an array for game: " + mongoId
                    );
                }

                for (JsonNode screenshot : screenshots) {

                    if (!screenshot.isTextual()
                            || screenshot.asText().isBlank()) {
                        throw new IllegalArgumentException(
                                "Invalid screenshot for game: " + mongoId
                        );
                    }

                    totalScreenshots++;
                }
            }

            // ----------------------------------
            // Supported operating systems
            // ----------------------------------

            JsonNode supportedOS = game.get("supportedOS");

            if (supportedOS != null && !supportedOS.isNull()) {

                if (!supportedOS.isArray()) {
                    throw new IllegalArgumentException(
                            "supportedOS must be an array for game: " + mongoId
                    );
                }

                Set<String> gameOS = new HashSet<>();

                for (JsonNode os : supportedOS) {

                    if (!os.isTextual()
                            || !SUPPORTED_OS.contains(os.asText())) {
                        throw new IllegalArgumentException(
                                "Invalid operating system for game: " + mongoId
                        );
                    }

                    if (!gameOS.add(os.asText())) {
                        throw new IllegalArgumentException(
                                "Duplicate supported OS for game: " + mongoId
                        );
                    }

                    totalSupportedOS++;
                }
            }

            // ----------------------------------
            // Monetization
            // ----------------------------------

            validateOptionalBoolean(game, "isPremium");
            validateOptionalDecimal(game, "price", true);

            // ----------------------------------
            // Statistics
            // ----------------------------------

            validateOptionalNonNegativeLong(game, "views");
            validateOptionalNonNegativeLong(game, "plays");
            validateOptionalNonNegativeLong(game, "downloads");
            validateOptionalNonNegativeDecimal(game, "revenue");
            validateOptionalNonNegativeLong(game, "favoritesCount");

            BigDecimal rating = optionalDecimal(
                    game, "rating", BigDecimal.ZERO
            );

            if (rating.compareTo(BigDecimal.ZERO) < 0
                    || rating.compareTo(BigDecimal.valueOf(5)) > 0
                    || rating.scale() > 1) {

                throw new IllegalArgumentException(
                        "Invalid game rating for game: " + mongoId
                );
            }

            // ----------------------------------
            // Moderation
            // ----------------------------------

            String status = optionalText(game, "status", "pending");

            if (!GAME_STATUSES.contains(status)) {
                throw new IllegalArgumentException(
                        "Invalid game status for game: " + mongoId
                );
            }

            validateOptionalBoolean(game, "isFeatured");
            validateOptionalBoolean(game, "isTrending");

            // ----------------------------------
            // Individual user ratings
            // ----------------------------------

            JsonNode userRatings = game.get("userRatings");

            if (userRatings != null && !userRatings.isNull()) {

                if (!userRatings.isArray()) {
                    throw new IllegalArgumentException(
                            "userRatings must be an array for game: " + mongoId
                    );
                }

                Set<String> ratedUsers = new HashSet<>();

                for (JsonNode userRating : userRatings) {

                    JsonNode userNode = userRating.get("user");

                    String ratingUserMongoId =
                            idMappingService.extractObjectId(userNode);

                    UUID ratingUserPostgresId =
                            idMappingService.getUuid(
                                    "users",
                                    ratingUserMongoId
                            );

                    if (ratingUserPostgresId == null) {
                        throw new IllegalArgumentException(
                                "Rating user mapping not found for game: "
                                        + mongoId
                        );
                    }

                    JsonNode ratingValue = userRating.get("rating");

                    if (ratingValue == null
                            || !ratingValue.isIntegralNumber()
                            || !ratingValue.canConvertToInt()
                            || ratingValue.asInt() < 1
                            || ratingValue.asInt() > 5) {

                        throw new IllegalArgumentException(
                                "Invalid individual user rating for game: "
                                        + mongoId
                        );
                    }

                    if (!ratedUsers.add(ratingUserMongoId)) {
                        throw new IllegalArgumentException(
                                "Duplicate user rating for game: " + mongoId
                        );
                    }

                    totalUserRatings++;
                }
            }

            // ----------------------------------
            // Timestamps
            // ----------------------------------

            parseDate(requiredNode(game, "createdAt"));
            parseDate(requiredNode(game, "updatedAt"));

            System.out.println("--------------------------------");
            System.out.println("Game validation successful");
            System.out.println("MongoDB ID: " + mongoId);
            System.out.println("PostgreSQL UUID: " + postgresId);
            System.out.println("Title: " + title);
            System.out.println("Developer UUID: " + developerPostgresId);

            validCount++;
        }

        System.out.println("--------------------------------");
        System.out.println("Total games validated: " + validCount);
        System.out.println("Total categories: " + totalCategories);
        System.out.println("Total screenshots: " + totalScreenshots);
        System.out.println("Total supported OS entries: " + totalSupportedOS);
        System.out.println("Total individual user ratings: " + totalUserRatings);
        System.out.println("Game validation completed!");
    }

    // ==========================================
    // GAME MIGRATION
    // ==========================================

    public void migrateGames(
            Connection connection,
            List<JsonNode> games
    ) throws SQLException {

        // Validate before starting insertion.
        validateGames(games);

        String[] targetTables = {
                "games",
                "game_categories",
                "game_screenshots",
                "game_supported_os",
                "game_user_ratings"
        };

        boolean previousAutoCommit = connection.getAutoCommit();

        try {

            connection.setAutoCommit(false);

            // Check that all target tables are empty.
            for (String table : targetTables) {

                try (PreparedStatement statement =
                             connection.prepareStatement(
                                     "SELECT COUNT(*) FROM " + table
                             );
                     ResultSet resultSet = statement.executeQuery()) {

                    resultSet.next();

                    long existingRecords = resultSet.getLong(1);

                    if (existingRecords > 0) {
                        throw new IllegalStateException(
                                "Table " + table + " is not empty. "
                                        + "Aborting game migration. "
                                        + "Existing records: "
                                        + existingRecords
                        );
                    }
                }
            }

            // ----------------------------------
            // SQL statements
            // ----------------------------------

            String gameSql = """
                    INSERT INTO games (
                        id,
                        title,
                        slug,
                        description,
                        short_description,
                        thumbnail_url,
                        trailer_url,
                        developer_id,
                        distribution_type,
                        build_file_key,
                        build_file_size,
                        build_uploaded_at,
                        version,
                        web_entry,
                        system_requirements,
                        is_premium,
                        price,
                        views,
                        rating,
                        plays,
                        downloads,
                        revenue,
                        favorites_count,
                        status,
                        is_featured,
                        is_trending,
                        created_at,
                        updated_at
                    )
                    VALUES (
                        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?
                    )
                    """;

            String categorySql = """
                    INSERT INTO game_categories (game_id, category)
                    VALUES (?, ?)
                    """;

            String screenshotSql = """
                    INSERT INTO game_screenshots (
                        game_id,
                        image_url,
                        display_order
                    )
                    VALUES (?, ?, ?)
                    """;

            String supportedOsSql = """
                    INSERT INTO game_supported_os (
                        game_id,
                        operating_system
                    )
                    VALUES (?, ?)
                    """;

            String ratingSql = """
                    INSERT INTO game_user_ratings (
                        game_id,
                        user_id,
                        rating
                    )
                    VALUES (?, ?, ?)
                    """;

            int gameCount = 0;
            int categoryCount = 0;
            int screenshotCount = 0;
            int supportedOsCount = 0;
            int ratingCount = 0;

            // ----------------------------------
            // Prepare statements
            // ----------------------------------

            try (
                    PreparedStatement gameStatement =
                            connection.prepareStatement(gameSql);

                    PreparedStatement categoryStatement =
                            connection.prepareStatement(categorySql);

                    PreparedStatement screenshotStatement =
                            connection.prepareStatement(screenshotSql);

                    PreparedStatement osStatement =
                            connection.prepareStatement(supportedOsSql);

                    PreparedStatement ratingStatement =
                            connection.prepareStatement(ratingSql)
            ) {

                for (JsonNode game : games) {

                    String mongoGameId =
                            idMappingService.extractObjectId(
                                    game.get("_id")
                            );

                    UUID gameId =
                            idMappingService.getUuid(
                                    "games",
                                    mongoGameId
                            );

                    String developerMongoId =
                            idMappingService.extractObjectId(
                                    game.get("developer")
                            );

                    UUID developerId =
                            idMappingService.getUuid(
                                    "users",
                                    developerMongoId
                            );

                    JsonNode build = game.get("build");

                    // ==================================
                    // MAIN GAME RECORD
                    // ==================================

                    gameStatement.setObject(1, gameId);
                    gameStatement.setString(2, game.get("title").asText());
                    gameStatement.setString(3, game.get("slug").asText());

                    gameStatement.setString(
                            4, optionalText(game, "description", "")
                    );

                    setNullableString(
                            gameStatement, 5, game.get("shortDescription")
                    );

                    setNullableString(
                            gameStatement, 6, game.get("thumbnailUrl")
                    );

                    setNullableString(
                            gameStatement, 7, game.get("trailerUrl")
                    );

                    gameStatement.setObject(8, developerId);

                    gameStatement.setString(
                            9, game.get("distributionType").asText()
                    );

                    setNullableString(
                            gameStatement,
                            10,
                            build == null ? null : build.get("fileKey")
                    );

                    JsonNode fileSize =
                            build == null ? null : build.get("fileSize");

                    if (fileSize == null || fileSize.isNull()) {
                        gameStatement.setNull(11, Types.BIGINT);
                    } else {
                        gameStatement.setLong(11, fileSize.asLong());
                    }

                    JsonNode uploadedAt =
                            build == null ? null : build.get("uploadedAt");

                    if (uploadedAt == null || uploadedAt.isNull()) {
                        gameStatement.setNull(12, Types.TIMESTAMP);
                    } else {
                        gameStatement.setTimestamp(
                                12, parseTimestamp(uploadedAt)
                        );
                    }

                    gameStatement.setString(
                            13, game.get("version").asText()
                    );

                    setNullableString(
                            gameStatement, 14, game.get("webEntry")
                    );

                    setNullableString(
                            gameStatement, 15, game.get("systemRequirements")
                    );

                    gameStatement.setBoolean(
                            16, optionalBoolean(game, "isPremium", false)
                    );

                    gameStatement.setBigDecimal(
                            17,
                            optionalDecimal(
                                    game, "price", BigDecimal.ZERO
                            ).setScale(2, RoundingMode.HALF_UP)
                    );

                    gameStatement.setLong(
                            18, optionalLong(game, "views", 0)
                    );

                    gameStatement.setBigDecimal(
                            19,
                            optionalDecimal(
                                    game, "rating", BigDecimal.ZERO
                            ).setScale(1, RoundingMode.HALF_UP)
                    );

                    gameStatement.setLong(
                            20, optionalLong(game, "plays", 0)
                    );

                    gameStatement.setLong(
                            21, optionalLong(game, "downloads", 0)
                    );

                    gameStatement.setBigDecimal(
                            22,
                            optionalDecimal(
                                    game, "revenue", BigDecimal.ZERO
                            ).setScale(2, RoundingMode.HALF_UP)
                    );

                    gameStatement.setLong(
                            23, optionalLong(game, "favoritesCount", 0)
                    );

                    gameStatement.setString(
                            24, optionalText(game, "status", "pending")
                    );

                    gameStatement.setBoolean(
                            25, optionalBoolean(game, "isFeatured", false)
                    );

                    gameStatement.setBoolean(
                            26, optionalBoolean(game, "isTrending", false)
                    );

                    gameStatement.setTimestamp(
                            27, parseTimestamp(game.get("createdAt"))
                    );

                    gameStatement.setTimestamp(
                            28, parseTimestamp(game.get("updatedAt"))
                    );

                    gameStatement.addBatch();
                    gameCount++;

                    // ==================================
                    // GAME CATEGORIES
                    // ==================================

                    JsonNode categories = game.get("categories");

                    if (categories != null && categories.isArray()) {

                        for (JsonNode category : categories) {

                            categoryStatement.setObject(1, gameId);
                            categoryStatement.setString(
                                    2, category.asText().trim()
                            );

                            categoryStatement.addBatch();
                            categoryCount++;
                        }
                    }

                    // ==================================
                    // GAME SCREENSHOTS
                    // ==================================

                    JsonNode screenshots = game.get("screenshots");

                    if (screenshots != null && screenshots.isArray()) {

                        for (int i = 0; i < screenshots.size(); i++) {

                            screenshotStatement.setObject(1, gameId);
                            screenshotStatement.setString(
                                    2, screenshots.get(i).asText()
                            );
                            screenshotStatement.setInt(3, i);

                            screenshotStatement.addBatch();
                            screenshotCount++;
                        }
                    }

                    // ==================================
                    // SUPPORTED OPERATING SYSTEMS
                    // ==================================

                    JsonNode supportedOS = game.get("supportedOS");

                    if (supportedOS != null && supportedOS.isArray()) {

                        for (JsonNode os : supportedOS) {

                            osStatement.setObject(1, gameId);
                            osStatement.setString(2, os.asText());

                            osStatement.addBatch();
                            supportedOsCount++;
                        }
                    }

                    // ==================================
                    // INDIVIDUAL USER RATINGS
                    // ==================================

                    JsonNode userRatings = game.get("userRatings");

                    if (userRatings != null && userRatings.isArray()) {

                        for (JsonNode userRating : userRatings) {

                            String ratingUserMongoId =
                                    idMappingService.extractObjectId(
                                            userRating.get("user")
                                    );

                            UUID ratingUserId =
                                    idMappingService.getUuid(
                                            "users",
                                            ratingUserMongoId
                                    );

                            if (ratingUserId == null) {
                                throw new IllegalStateException(
                                        "User UUID mapping not found: "
                                                + ratingUserMongoId
                                );
                            }

                            ratingStatement.setObject(1, gameId);
                            ratingStatement.setObject(2, ratingUserId);

                            ratingStatement.setShort(
                                    3,
                                    (short) userRating.get("rating").asInt()
                            );

                            ratingStatement.addBatch();
                            ratingCount++;
                        }
                    }
                }

                // Execute all batches.
                gameStatement.executeBatch();

                if (categoryCount > 0) {
                    categoryStatement.executeBatch();
                }

                if (screenshotCount > 0) {
                    screenshotStatement.executeBatch();
                }

                if (supportedOsCount > 0) {
                    osStatement.executeBatch();
                }

                if (ratingCount > 0) {
                    ratingStatement.executeBatch();
                }
            }

            // All inserts succeeded.
            connection.commit();

            System.out.println("--------------------------------");
            System.out.println("Game migration completed!");
            System.out.println("Games inserted: " + gameCount);
            System.out.println("Categories inserted: " + categoryCount);
            System.out.println("Screenshots inserted: " + screenshotCount);
            System.out.println("Supported OS inserted: " + supportedOsCount);
            System.out.println("Individual ratings inserted: " + ratingCount);

        } catch (Exception e) {

            connection.rollback();

            System.err.println(
                    "Game migration failed. Transaction rolled back."
            );

            throw new SQLException(
                    "Unable to migrate games.",
                    e
            );

        } finally {

            connection.setAutoCommit(previousAutoCommit);
        }
    }

    // ==========================================
    // HELPER METHODS
    // ==========================================

    private JsonNode requiredNode(JsonNode document, String field) {

        JsonNode value = document.get(field);

        if (value == null || value.isNull()) {
            throw new IllegalArgumentException(
                    "Missing required field: " + field
            );
        }

        return value;
    }

    private String requiredText(JsonNode document, String field) {

        JsonNode value = requiredNode(document, field);

        if (!value.isTextual() || value.asText().isBlank()) {
            throw new IllegalArgumentException(
                    "Missing or invalid required text field: " + field
            );
        }

        return value.asText();
    }

    private String optionalText(
            JsonNode document,
            String field,
            String defaultValue
    ) {

        JsonNode value = document.get(field);

        if (value == null || value.isNull()) {
            return defaultValue;
        }

        if (!value.isTextual()) {
            throw new IllegalArgumentException(
                    "Invalid text field: " + field
            );
        }

        return value.asText();
    }

    private void validateOptionalText(
            JsonNode document,
            String field,
            String mongoId
    ) {

        JsonNode value = document.get(field);

        if (value != null && !value.isNull() && !value.isTextual()) {
            throw new IllegalArgumentException(
                    "Invalid text field " + field + " for game: " + mongoId
            );
        }
    }

    private void checkMaxLength(
            String value,
            int maxLength,
            String field,
            String mongoId
    ) {

        if (value.length() > maxLength) {
            throw new IllegalArgumentException(
                    field + " exceeds " + maxLength
                            + " characters for game: " + mongoId
            );
        }
    }

    private void validateOptionalBoolean(JsonNode document, String field) {

        JsonNode value = document.get(field);

        if (value != null && !value.isNull() && !value.isBoolean()) {
            throw new IllegalArgumentException(
                    "Invalid Boolean field: " + field
            );
        }
    }

    private boolean optionalBoolean(
            JsonNode document,
            String field,
            boolean defaultValue
    ) {

        JsonNode value = document.get(field);

        if (value == null || value.isNull()) {
            return defaultValue;
        }

        return value.asBoolean();
    }

    private void validateOptionalNonNegativeLong(
            JsonNode document,
            String field
    ) {

        JsonNode value = document.get(field);

        if (value == null || value.isNull()) {
            return;
        }

        if (!value.isIntegralNumber()
                || !value.canConvertToLong()
                || value.asLong() < 0) {

            throw new IllegalArgumentException(
                    "Invalid non-negative number: " + field
            );
        }
    }

    private long optionalLong(
            JsonNode document,
            String field,
            long defaultValue
    ) {

        JsonNode value = document.get(field);

        if (value == null || value.isNull()) {
            return defaultValue;
        }

        return value.asLong();
    }

    private void validateOptionalDecimal(
            JsonNode document,
            String field,
            boolean allowNull
    ) {

        JsonNode value = document.get(field);

        if (value == null || value.isNull()) {
            if (allowNull) {
                return;
            }

            throw new IllegalArgumentException(
                    "Missing decimal field: " + field
            );
        }

        if (!value.isNumber()) {
            throw new IllegalArgumentException(
                    "Invalid decimal field: " + field
            );
        }
    }

    private void validateOptionalNonNegativeDecimal(
            JsonNode document,
            String field
    ) {

        JsonNode value = document.get(field);

        if (value == null || value.isNull()) {
            return;
        }

        if (!value.isNumber()
                || value.decimalValue().compareTo(BigDecimal.ZERO) < 0) {

            throw new IllegalArgumentException(
                    "Invalid non-negative decimal field: " + field
            );
        }
    }

    private BigDecimal optionalDecimal(
            JsonNode document,
            String field,
            BigDecimal defaultValue
    ) {

        JsonNode value = document.get(field);

        if (value == null || value.isNull()) {
            return defaultValue;
        }

        if (!value.isNumber()) {
            throw new IllegalArgumentException(
                    "Invalid decimal field: " + field
            );
        }

        return value.decimalValue();
    }

    private void setNullableString(
            PreparedStatement statement,
            int index,
            JsonNode value
    ) throws SQLException {

        if (value == null || value.isNull()) {
            statement.setNull(index, Types.VARCHAR);
        } else {
            if (!value.isTextual()) {
                throw new IllegalArgumentException(
                        "Expected text value at parameter " + index
                );
            }

            statement.setString(index, value.asText());
        }
    }

    private void parseDate(JsonNode value) {
        parseTimestamp(value);
    }

    private Timestamp parseTimestamp(JsonNode value) {

        if (value == null || value.isNull()) {
            throw new IllegalArgumentException("Missing date value.");
        }

        JsonNode dateValue = value.isObject()
                ? value.get("$date")
                : value;

        if (dateValue == null || dateValue.isNull()) {
            throw new IllegalArgumentException("Invalid date structure.");
        }

        if (dateValue.isIntegralNumber()
                && dateValue.canConvertToLong()) {

            return Timestamp.from(
                    Instant.ofEpochMilli(dateValue.asLong())
            );
        }

        if (dateValue.isTextual()) {

            String dateText = dateValue.asText();

            try {
                return Timestamp.from(Instant.parse(dateText));
            } catch (DateTimeParseException ignored) {
            }

            try {
                return Timestamp.from(
                        OffsetDateTime.parse(dateText).toInstant()
                );
            } catch (DateTimeParseException ignored) {
            }

            try {
                return Timestamp.valueOf(
                        LocalDateTime.parse(dateText)
                );
            } catch (DateTimeParseException ignored) {
            }
        }

        throw new IllegalArgumentException("Invalid date value.");
    }
}
