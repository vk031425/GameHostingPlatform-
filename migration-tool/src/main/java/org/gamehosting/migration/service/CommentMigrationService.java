
package org.gamehosting.migration.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.gamehosting.migration.mapper.IdMappingService;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class CommentMigrationService {

    private final IdMappingService idMappingService;

    public CommentMigrationService(IdMappingService idMappingService) {
        this.idMappingService = idMappingService;
    }

    // ==========================================
    // VALIDATION
    // ==========================================

    public void validateComments(List<JsonNode> comments) {

        if (comments == null || comments.isEmpty()) {
            throw new IllegalArgumentException(
                    "Comments collection is empty."
            );
        }

        Set<String> commentIds = new HashSet<>();

        int totalLikes = 0;
        int totalReports = 0;
        int orphanGames = 0;

        // --------------------------------------
        // First pass: validate comment documents
        // --------------------------------------

        for (JsonNode comment : comments) {

            String mongoId = extractRequiredId(
                    comment.get("_id"),
                    "comment _id"
            );

            if (!commentIds.add(mongoId)) {
                throw new IllegalArgumentException(
                        "Duplicate comment ID: " + mongoId
                );
            }

            UUID postgresCommentId =
                    idMappingService.getUuid("comments", mongoId);

            if (postgresCommentId == null) {
                throw new IllegalArgumentException(
                        "Comment ID mapping not found: " + mongoId
                );
            }

            // ----------------------------------
            // Game reference
            // ----------------------------------

            String gameMongoId = extractRequiredId(
                    comment.get("game"),
                    "game reference for comment " + mongoId
            );

            UUID gamePostgresId = findGameUuid(gameMongoId);

            if (gamePostgresId == null) {
                orphanGames++;

                System.out.println(
                        "Orphan game reference detected: "
                                + gameMongoId
                                + " (will preserve as legacy ID)"
                );
            }

            // ----------------------------------
            // User reference
            // ----------------------------------

            String userMongoId = extractRequiredId(
                    comment.get("user"),
                    "user reference for comment " + mongoId
            );

            UUID userPostgresId =
                    idMappingService.getUuid("users", userMongoId);

            if (userPostgresId == null) {
                throw new IllegalArgumentException(
                        "Comment author mapping not found. Comment: "
                                + mongoId
                );
            }

            // ----------------------------------
            // Content
            // ----------------------------------

            JsonNode contentNode = comment.get("content");

            if (contentNode == null || !contentNode.isTextual()) {
                throw new IllegalArgumentException(
                        "Invalid comment content: " + mongoId
                );
            }

            String content = contentNode.asText().trim();

            if (content.isEmpty() || content.length() > 500) {
                throw new IllegalArgumentException(
                        "Comment content must contain 1-500 characters: "
                                + mongoId
                );
            }

            // ----------------------------------
            // Parent reference
            // ----------------------------------

            JsonNode parentNode = comment.get("parent");

            if (parentNode != null && !parentNode.isNull()) {

                String parentMongoId = extractRequiredId(
                        parentNode,
                        "parent reference for comment " + mongoId
                );

                UUID parentPostgresId =
                        idMappingService.getUuid(
                                "comments",
                                parentMongoId
                        );

                if (parentPostgresId == null) {
                    throw new IllegalArgumentException(
                            "Parent comment mapping not found. Comment: "
                                    + mongoId
                                    + ", parent: "
                                    + parentMongoId
                    );
                }

                if (mongoId.equals(parentMongoId)) {
                    throw new IllegalArgumentException(
                            "Comment cannot be its own parent: " + mongoId
                    );
                }
            }

            // ----------------------------------
            // Likes
            // ----------------------------------

            JsonNode likes = comment.get("likes");

            if (likes != null && !likes.isNull()) {

                if (!likes.isArray()) {
                    throw new IllegalArgumentException(
                            "Comment likes must be an array: " + mongoId
                    );
                }

                Set<String> likedUsers = new HashSet<>();

                for (JsonNode likeNode : likes) {

                    String likeUserMongoId = extractRequiredId(
                            likeNode,
                            "like user in comment " + mongoId
                    );

                    UUID likeUserPostgresId =
                            idMappingService.getUuid(
                                    "users",
                                    likeUserMongoId
                            );

                    if (likeUserPostgresId == null) {
                        throw new IllegalArgumentException(
                                "Like user mapping not found. Comment: "
                                        + mongoId
                        );
                    }

                    if (!likedUsers.add(likeUserMongoId)) {
                        throw new IllegalArgumentException(
                                "Duplicate like found. Comment: " + mongoId
                        );
                    }

                    totalLikes++;
                }
            }

            // ----------------------------------
            // Reports
            // ----------------------------------

            JsonNode reports = comment.get("reports");

            if (reports != null && !reports.isNull()) {

                if (!reports.isArray()) {
                    throw new IllegalArgumentException(
                            "Comment reports must be an array: " + mongoId
                    );
                }

                for (JsonNode report : reports) {

                    if (!report.isObject()) {
                        throw new IllegalArgumentException(
                                "Invalid report object in comment: " + mongoId
                        );
                    }

                    JsonNode reportUser = report.get("user");

                    // V5 allows report user_id to be NULL.
                    if (reportUser != null && !reportUser.isNull()) {

                        String reportUserMongoId = extractRequiredId(
                                reportUser,
                                "report user in comment " + mongoId
                        );

                        UUID reportUserPostgresId =
                                idMappingService.getUuid(
                                        "users",
                                        reportUserMongoId
                                );

                        if (reportUserPostgresId == null) {
                            throw new IllegalArgumentException(
                                    "Report user mapping not found. Comment: "
                                            + mongoId
                            );
                        }
                    }

                    JsonNode reason = report.get("reason");

                    if (reason != null
                            && !reason.isNull()
                            && !reason.isTextual()) {

                        throw new IllegalArgumentException(
                                "Invalid report reason. Comment: " + mongoId
                        );
                    }

                    totalReports++;
                }
            }

            // ----------------------------------
            // Boolean fields
            // ----------------------------------

            validateOptionalBoolean(comment, "isEdited");
            validateOptionalBoolean(comment, "isDeleted");

            // ----------------------------------
            // Timestamps
            // ----------------------------------

            parseTimestamp(requiredNode(comment, "createdAt"));
            parseTimestamp(requiredNode(comment, "updatedAt"));
        }

        // --------------------------------------
        // Second pass: verify all parent IDs exist
        // --------------------------------------

        for (JsonNode comment : comments) {

            String mongoId = extractRequiredId(
                    comment.get("_id"),
                    "comment _id"
            );

            JsonNode parentNode = comment.get("parent");

            if (parentNode != null && !parentNode.isNull()) {

                String parentMongoId = extractRequiredId(
                        parentNode,
                        "parent reference for comment " + mongoId
                );

                if (!commentIds.contains(parentMongoId)) {
                    throw new IllegalArgumentException(
                            "Parent comment is missing from export. Comment: "
                                    + mongoId
                                    + ", parent: "
                                    + parentMongoId
                    );
                }
            }
        }

        // --------------------------------------
        // Summary
        // --------------------------------------

        System.out.println("--------------------------------");
        System.out.println("Comment validation successful");
        System.out.println("Total comments: " + comments.size());
        System.out.println("Total likes: " + totalLikes);
        System.out.println("Total reports: " + totalReports);
        System.out.println("Orphan game references: " + orphanGames);
        System.out.println("Comment validation completed!");
    }

    // ==========================================
    // MIGRATION
    // ==========================================

    public void migrateComments(
            Connection connection,
            List<JsonNode> comments
    ) throws SQLException {

        validateComments(comments);

        boolean previousAutoCommit = connection.getAutoCommit();

        try {

            connection.setAutoCommit(false);

            // ----------------------------------
            // Ensure target tables are empty
            // ----------------------------------

            ensureTableEmpty(connection, "comments");
            ensureTableEmpty(connection, "comment_likes");
            ensureTableEmpty(connection, "comment_reports");

            // ----------------------------------
            // SQL statements
            // ----------------------------------

            String insertCommentSql = """
                    INSERT INTO comments (
                        id,
                        game_id,
                        legacy_game_id,
                        user_id,
                        parent_id,
                        content,
                        is_edited,
                        is_deleted,
                        created_at,
                        updated_at
                    )
                    VALUES (?, ?, ?, ?, NULL, ?, ?, ?, ?, ?)
                    """;

            String updateParentSql = """
                    UPDATE comments
                    SET parent_id = ?
                    WHERE id = ?
                    """;

            String insertLikeSql = """
                    INSERT INTO comment_likes (
                        comment_id,
                        user_id
                    )
                    VALUES (?, ?)
                    """;

            String insertReportSql = """
                    INSERT INTO comment_reports (
                        comment_id,
                        user_id,
                        reason
                    )
                    VALUES (?, ?, ?)
                    """;

            int commentsInserted = 0;
            int likesInserted = 0;
            int reportsInserted = 0;

            // ==================================
            // PASS 1: INSERT COMMENTS
            // Parent IDs are temporarily NULL.
            // ==================================

            try (PreparedStatement commentStatement =
                         connection.prepareStatement(insertCommentSql)) {

                for (JsonNode comment : comments) {

                    String mongoId = extractRequiredId(
                            comment.get("_id"),
                            "comment _id"
                    );

                    UUID commentId =
                            idMappingService.getUuid("comments", mongoId);

                    String gameMongoId = extractRequiredId(
                            comment.get("game"),
                            "game reference"
                    );

                    // This returns null for an orphan game.
                    UUID gameId = findGameUuid(gameMongoId);

                    String userMongoId = extractRequiredId(
                            comment.get("user"),
                            "comment user"
                    );

                    UUID userId =
                            idMappingService.getUuid("users", userMongoId);

                    // Comment ID
                    commentStatement.setObject(1, commentId);

                    // Game ID or legacy game ID
                    if (gameId != null) {

                        commentStatement.setObject(2, gameId);
                        commentStatement.setNull(3, Types.VARCHAR);

                    } else {

                        commentStatement.setNull(2, Types.OTHER);
                        commentStatement.setString(3, gameMongoId);
                    }

                    // User ID
                    commentStatement.setObject(4, userId);

                    // Content
                    commentStatement.setString(
                            5,
                            comment.get("content").asText().trim()
                    );

                    // isEdited
                    commentStatement.setBoolean(
                            6,
                            optionalBoolean(comment, "isEdited", false)
                    );

                    // isDeleted
                    commentStatement.setBoolean(
                            7,
                            optionalBoolean(comment, "isDeleted", false)
                    );

                    // Timestamps
                    commentStatement.setTimestamp(
                            8,
                            Timestamp.valueOf(
                                    parseTimestamp(comment.get("createdAt"))
                            )
                    );

                    commentStatement.setTimestamp(
                            9,
                            Timestamp.valueOf(
                                    parseTimestamp(comment.get("updatedAt"))
                            )
                    );

                    commentStatement.addBatch();
                    commentsInserted++;
                }

                commentStatement.executeBatch();
            }

            // ==================================
            // PASS 2: UPDATE PARENT REFERENCES
            // ==================================

            try (PreparedStatement parentStatement =
                         connection.prepareStatement(updateParentSql)) {

                for (JsonNode comment : comments) {

                    JsonNode parentNode = comment.get("parent");

                    if (parentNode == null || parentNode.isNull()) {
                        continue;
                    }

                    String mongoId = extractRequiredId(
                            comment.get("_id"),
                            "comment _id"
                    );

                    String parentMongoId = extractRequiredId(
                            parentNode,
                            "parent reference"
                    );

                    UUID commentId =
                            idMappingService.getUuid("comments", mongoId);

                    UUID parentId =
                            idMappingService.getUuid(
                                    "comments",
                                    parentMongoId
                            );

                    parentStatement.setObject(1, parentId);
                    parentStatement.setObject(2, commentId);

                    parentStatement.addBatch();
                }

                parentStatement.executeBatch();
            }

            // ==================================
            // PASS 3: INSERT COMMENT LIKES
            // ==================================

            try (PreparedStatement likeStatement =
                         connection.prepareStatement(insertLikeSql)) {

                for (JsonNode comment : comments) {

                    String mongoId = extractRequiredId(
                            comment.get("_id"),
                            "comment _id"
                    );

                    UUID commentId =
                            idMappingService.getUuid("comments", mongoId);

                    JsonNode likes = comment.get("likes");

                    if (likes == null || likes.isNull()) {
                        continue;
                    }

                    for (JsonNode likeNode : likes) {

                        String likeUserMongoId = extractRequiredId(
                                likeNode,
                                "like user"
                        );

                        UUID likeUserId =
                                idMappingService.getUuid(
                                        "users",
                                        likeUserMongoId
                                );

                        likeStatement.setObject(1, commentId);
                        likeStatement.setObject(2, likeUserId);

                        likeStatement.addBatch();
                        likesInserted++;
                    }
                }

                likeStatement.executeBatch();
            }

            // ==================================
            // PASS 4: INSERT COMMENT REPORTS
            // ==================================

            try (PreparedStatement reportStatement =
                         connection.prepareStatement(insertReportSql)) {

                for (JsonNode comment : comments) {

                    String mongoId = extractRequiredId(
                            comment.get("_id"),
                            "comment _id"
                    );

                    UUID commentId =
                            idMappingService.getUuid("comments", mongoId);

                    JsonNode reports = comment.get("reports");

                    if (reports == null || reports.isNull()) {
                        continue;
                    }

                    for (JsonNode report : reports) {

                        JsonNode reportUser = report.get("user");

                        if (reportUser == null || reportUser.isNull()) {

                            reportStatement.setNull(2, Types.OTHER);

                        } else {

                            String reportUserMongoId = extractRequiredId(
                                    reportUser,
                                    "report user"
                            );

                            UUID reportUserId =
                                    idMappingService.getUuid(
                                            "users",
                                            reportUserMongoId
                                    );

                            reportStatement.setObject(2, reportUserId);
                        }

                        JsonNode reason = report.get("reason");

                        if (reason == null || reason.isNull()) {

                            reportStatement.setNull(3, Types.VARCHAR);

                        } else {

                            reportStatement.setString(
                                    3,
                                    reason.asText()
                            );
                        }

                        reportStatement.setObject(1, commentId);

                        reportStatement.addBatch();
                        reportsInserted++;
                    }
                }

                reportStatement.executeBatch();
            }

            // ==================================
            // COMMIT
            // ==================================

            connection.commit();

            System.out.println("--------------------------------");
            System.out.println("Comment migration completed!");
            System.out.println("Comments inserted: " + commentsInserted);
            System.out.println("Likes inserted: " + likesInserted);
            System.out.println("Reports inserted: " + reportsInserted);
            System.out.println("--------------------------------");

        } catch (Exception e) {

            try {
                connection.rollback();
            } catch (SQLException rollbackException) {
                e.addSuppressed(rollbackException);
            }

            throw new SQLException(
                    "Comment migration failed. Transaction rolled back.",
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

            // No mapping means this is an orphan game reference.
            return null;
        }
    }

    // ==========================================
    // HELPER METHODS
    // ==========================================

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

    private JsonNode requiredNode(
            JsonNode document,
            String field
    ) {

        JsonNode value = document.get(field);

        if (value == null || value.isNull()) {
            throw new IllegalArgumentException(
                    "Missing required field: " + field
            );
        }

        return value;
    }

    private String extractRequiredId(
            JsonNode node,
            String fieldDescription
    ) {

        if (node == null || node.isNull()) {
            throw new IllegalArgumentException(
                    "Missing " + fieldDescription
            );
        }

        String id = idMappingService.extractObjectId(node);

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid " + fieldDescription
            );
        }

        return id;
    }

    private void validateOptionalBoolean(
            JsonNode document,
            String field
    ) {

        JsonNode value = document.get(field);

        if (value != null && !value.isNull() && !value.isBoolean()) {
            throw new IllegalArgumentException(
                    "Invalid boolean field: " + field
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

    private LocalDateTime parseTimestamp(JsonNode value) {

        if (value == null || value.isNull()) {
            throw new IllegalArgumentException(
                    "Missing timestamp."
            );
        }

        if (value.isObject() && value.has("$date")) {

            JsonNode dateNode = value.get("$date");

            if (dateNode.isNumber()) {
                return LocalDateTime.ofInstant(
                        Instant.ofEpochMilli(dateNode.asLong()),
                        ZoneOffset.UTC
                );
            }

            if (!dateNode.isTextual()) {
                throw new IllegalArgumentException(
                        "Invalid MongoDB date value."
                );
            }

            return parseDateText(dateNode.asText());
        }

        if (value.isTextual()) {
            return parseDateText(value.asText());
        }

        throw new IllegalArgumentException(
                "Unsupported timestamp format: " + value
        );
    }

    private LocalDateTime parseDateText(String value) {

        try {
            return LocalDateTime.ofInstant(
                    Instant.parse(value),
                    ZoneOffset.UTC
            );
        } catch (Exception ignored) {
            // Try offset date-time next.
        }

        try {
            return OffsetDateTime.parse(value).toLocalDateTime();
        } catch (Exception ignored) {
            // Try local date-time next.
        }

        try {
            return LocalDateTime.parse(value);
        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "Invalid timestamp: " + value,
                    e
            );
        }
    }
}
