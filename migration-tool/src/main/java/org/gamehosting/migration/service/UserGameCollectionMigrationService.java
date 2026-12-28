
package org.gamehosting.migration.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.gamehosting.migration.mapper.IdMappingService;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class UserGameCollectionMigrationService {

    private static final String[][] COLLECTION_FIELDS = {
            {"recentlyPlayed", "RECENTLY_PLAYED"},
            {"purchasedGames", "PURCHASED"},
            {"favoriteGames", "FAVORITE"},
            {"wishlist", "WISHLIST"}
    };

    private final IdMappingService idMappingService;

    public UserGameCollectionMigrationService(
            IdMappingService idMappingService
    ) {
        this.idMappingService = idMappingService;
    }

    // ==========================================
    // VALIDATION
    // ==========================================

    public void validateCollections(List<JsonNode> users) {

        if (users == null || users.isEmpty()) {
            throw new IllegalArgumentException(
                    "Users collection is empty."
            );
        }

        int totalEntries = 0;
        int orphanReferences = 0;

        for (JsonNode user : users) {

            String userMongoId = extractRequiredId(
                    user.get("_id"),
                    "user _id"
            );

            UUID userId = idMappingService.getUuid(
                    "users",
                    userMongoId
            );

            if (userId == null) {
                throw new IllegalArgumentException(
                        "User mapping not found: " + userMongoId
                );
            }

            // Validate all four collection arrays.
            for (String[] definition : COLLECTION_FIELDS) {

                String fieldName = definition[0];
                String collectionType = definition[1];

                JsonNode games = user.get(fieldName);

                if (games == null || games.isNull()) {
                    continue;
                }

                if (!games.isArray()) {
                    throw new IllegalArgumentException(
                            fieldName + " must be an array. User: "
                                    + userMongoId
                    );
                }

                Set<String> uniqueGameIds = new HashSet<>();

                for (JsonNode gameNode : games) {

                    String gameMongoId = extractRequiredId(
                            gameNode,
                            "game in " + fieldName
                    );

                    // Prevent duplicate entries within the same
                    // user's collection type.
                    if (!uniqueGameIds.add(gameMongoId)) {
                        throw new IllegalArgumentException(
                                "Duplicate game in " + collectionType
                                        + ". User: " + userMongoId
                                        + ", Game: " + gameMongoId
                        );
                    }

                    UUID gameId = findGameUuid(gameMongoId);

                    if (gameId == null) {
                        orphanReferences++;
                    }

                    totalEntries++;
                }
            }
        }

        System.out.println("--------------------------------");
        System.out.println("User game collection validation successful");
        System.out.println("Total users checked: " + users.size());
        System.out.println("Total collection entries: " + totalEntries);
        System.out.println(
                "Orphan game references: " + orphanReferences
        );
        System.out.println("Collection validation completed!");
    }

    // ==========================================
    // MIGRATION
    // ==========================================

    public void migrateCollections(
            Connection connection,
            List<JsonNode> users
    ) throws SQLException {

        validateCollections(users);

        boolean previousAutoCommit = connection.getAutoCommit();

        try {

            connection.setAutoCommit(false);

            ensureTableEmpty(
                    connection,
                    "user_game_collections"
            );

            String insertSql = """
                    INSERT INTO user_game_collections (
                        user_id,
                        game_id,
                        legacy_game_id,
                        collection_type,
                        display_order
                    )
                    VALUES (?, ?, ?, ?, ?)
                    """;

            int inserted = 0;
            int orphanReferences = 0;

            try (PreparedStatement statement =
                         connection.prepareStatement(insertSql)) {

                for (JsonNode user : users) {

                    String userMongoId = extractRequiredId(
                            user.get("_id"),
                            "user _id"
                    );

                    UUID userId = idMappingService.getUuid(
                            "users",
                            userMongoId
                    );

                    // Process each collection independently.
                    for (String[] definition : COLLECTION_FIELDS) {

                        String fieldName = definition[0];
                        String collectionType = definition[1];

                        JsonNode games = user.get(fieldName);

                        if (games == null || games.isNull()) {
                            continue;
                        }

                        for (int index = 0; index < games.size(); index++) {

                            JsonNode gameNode = games.get(index);

                            String gameMongoId = extractRequiredId(
                                    gameNode,
                                    "game in " + fieldName
                            );

                            UUID gameId = findGameUuid(gameMongoId);

                            // User ID
                            statement.setObject(1, userId);

                            // Game ID or legacy game ID
                            if (gameId != null) {

                                statement.setObject(2, gameId);
                                statement.setNull(3, Types.VARCHAR);

                            } else {

                                statement.setNull(2, Types.OTHER);
                                statement.setString(3, gameMongoId);

                                orphanReferences++;
                            }

                            // Collection type
                            statement.setString(4, collectionType);

                            // Preserve original array order.
                            statement.setInt(5, index);

                            statement.addBatch();
                            inserted++;
                        }
                    }
                }

                statement.executeBatch();
            }

            connection.commit();

            System.out.println("--------------------------------");
            System.out.println(
                    "User game collection migration completed!"
            );
            System.out.println(
                    "Collection entries inserted: " + inserted
            );
            System.out.println(
                    "Orphan game references preserved: "
                            + orphanReferences
            );
            System.out.println("--------------------------------");

        } catch (Exception e) {

            try {
                connection.rollback();
            } catch (SQLException rollbackException) {
                e.addSuppressed(rollbackException);
            }

            throw new SQLException(
                    "User game collection migration failed. "
                            + "Transaction rolled back.",
                    e
            );

        } finally {

            connection.setAutoCommit(previousAutoCommit);
        }
    }

    // ==========================================
    // GAME UUID LOOKUP
    // ==========================================

    private UUID findGameUuid(String gameMongoId) {

        try {

            return idMappingService.getUuid(
                    "games",
                    gameMongoId
            );

        } catch (IllegalArgumentException e) {

            // The original game is missing from the games export.
            // Its MongoDB ID will be stored in legacy_game_id.
            return null;
        }
    }

    // ==========================================
    // HELPER METHODS
    // ==========================================

    private String extractRequiredId(
            JsonNode node,
            String description
    ) {

        if (node == null || node.isNull()) {
            throw new IllegalArgumentException(
                    "Missing " + description
            );
        }

        String id = idMappingService.extractObjectId(node);

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid " + description
            );
        }

        return id;
    }

    private void ensureTableEmpty(
            Connection connection,
            String tableName
    ) throws SQLException {

        String sql = "SELECT COUNT(*) FROM " + tableName;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            resultSet.next();

            long count = resultSet.getLong(1);

            if (count > 0) {
                throw new IllegalStateException(
                        "Table " + tableName
                                + " is not empty. Found "
                                + count + " rows."
                );
            }
        }
    }
}
