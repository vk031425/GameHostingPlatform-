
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
import java.time.format.DateTimeParseException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class UserMigrationService {

    private final IdMappingService idMappingService;

    public UserMigrationService(IdMappingService idMappingService) {
        this.idMappingService = idMappingService;
    }

    // ==========================================
    // VALIDATION
    // ==========================================

    public void validateUsers(List<JsonNode> users) {

        if (users == null || users.isEmpty()) {
            throw new IllegalArgumentException(
                    "Users collection is empty or missing."
            );
        }

        Set<String> usernames = new HashSet<>();
        Set<String> emails = new HashSet<>();

        int validCount = 0;

        for (JsonNode user : users) {

            String mongoId =
                    idMappingService.extractObjectId(user.get("_id"));

            UUID postgresId =
                    idMappingService.getUuid("users", mongoId);

            if (postgresId == null) {
                throw new IllegalArgumentException(
                        "UUID mapping not found for user: " + mongoId
                );
            }

            String fullName = requiredText(user, "fullName");
            String username = requiredText(user, "username");
            String email = requiredText(user, "email");
            String password = requiredText(user, "password");

            if (!username.equals(username.trim())
                    || !username.matches("^[a-z0-9_]{3,20}$")) {
                throw new IllegalArgumentException(
                        "Invalid username for user: " + mongoId
                );
            }

            if (!usernames.add(username)) {
                throw new IllegalArgumentException(
                        "Duplicate username: " + username
                );
            }

            if (!email.equals(email.trim())) {
                throw new IllegalArgumentException(
                        "Email contains leading or trailing spaces: " + mongoId
                );
            }

            if (!emails.add(email.toLowerCase())) {
                throw new IllegalArgumentException(
                        "Duplicate email detected for user: " + mongoId
                );
            }

            if (password.isBlank()) {
                throw new IllegalArgumentException(
                        "Empty password for user: " + mongoId
                );
            }

            validateBoolean(user, "isVerified");
            validateBoolean(user, "isBlocked");

            JsonNode profilePicture = user.get("profilepic");

            if (profilePicture != null
                    && !profilePicture.isNull()
                    && !profilePicture.isTextual()) {
                throw new IllegalArgumentException(
                        "Invalid profilepic for user: " + mongoId
                );
            }

            validateNonNegativeLong(user, "gamesPlayed");
            validateNonNegativeLong(user, "reviewsPosted");

            validateDate(user, "createdAt");
            validateDate(user, "updatedAt");

            System.out.println("--------------------------------");
            System.out.println("User validation successful");
            System.out.println("MongoDB ID: " + mongoId);
            System.out.println("PostgreSQL UUID: " + postgresId);
            System.out.println("Username: " + username);

            validCount++;
        }

        System.out.println("--------------------------------");
        System.out.println("Total users validated: " + validCount);
        System.out.println("User validation completed!");
    }

    // ==========================================
    // DATABASE INSERTION
    // ==========================================

    public void migrateUsers(
            Connection connection,
            List<JsonNode> users
    ) throws SQLException {

        // Always validate before inserting.
        validateUsers(users);

        String countSql = "SELECT COUNT(*) FROM users";

        try (PreparedStatement statement =
                     connection.prepareStatement(countSql);
             ResultSet resultSet = statement.executeQuery()) {

            resultSet.next();

            long existingUsers = resultSet.getLong(1);

            if (existingUsers > 0) {
                throw new IllegalStateException(
                        "Users table is not empty. "
                                + "Aborting migration to prevent duplicates. "
                                + "Existing records: " + existingUsers
                );
            }
        }

        String insertSql = """
                INSERT INTO users (
                    id,
                    full_name,
                    username,
                    email,
                    password,
                    is_verified,
                    is_blocked,
                    profile_picture,
                    games_played,
                    reviews_posted,
                    created_at,
                    updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        boolean previousAutoCommit = connection.getAutoCommit();

        try {

            connection.setAutoCommit(false);

            try (PreparedStatement statement =
                         connection.prepareStatement(insertSql)) {

                for (JsonNode user : users) {

                    String mongoId =
                            idMappingService.extractObjectId(
                                    user.get("_id")
                            );

                    UUID postgresId =
                            idMappingService.getUuid("users", mongoId);

                    statement.setObject(1, postgresId);
                    statement.setString(2, requiredText(user, "fullName"));
                    statement.setString(3, requiredText(user, "username"));
                    statement.setString(4, requiredText(user, "email"));

                    // Preserve the existing password hash exactly.
                    statement.setString(5, requiredText(user, "password"));

                    statement.setBoolean(
                            6, user.get("isVerified").asBoolean()
                    );

                    statement.setBoolean(
                            7, user.get("isBlocked").asBoolean()
                    );

                    JsonNode profilePicture = user.get("profilepic");

                    if (profilePicture == null || profilePicture.isNull()) {
                        statement.setNull(8, Types.VARCHAR);
                    } else {
                        statement.setString(8, profilePicture.asText());
                    }

                    statement.setLong(
                            9, user.get("gamesPlayed").asLong()
                    );

                    statement.setLong(
                            10, user.get("reviewsPosted").asLong()
                    );

                    statement.setTimestamp(
                            11, parseDate(user.get("createdAt"))
                    );

                    statement.setTimestamp(
                            12, parseDate(user.get("updatedAt"))
                    );

                    statement.addBatch();
                }

                int[] results = statement.executeBatch();

                connection.commit();

                System.out.println("--------------------------------");
                System.out.println("User insertion completed!");
                System.out.println(
                        "Users processed: " + results.length
                );
                System.out.println(
                        "PostgreSQL users table updated successfully."
                );
            }

        } catch (Exception e) {

            connection.rollback();

            System.err.println(
                    "User migration failed. Transaction rolled back."
            );

            throw new SQLException(
                    "Unable to migrate users.",
                    e
            );

        } finally {

            connection.setAutoCommit(previousAutoCommit);
        }
    }

    // ==========================================
    // HELPER METHODS
    // ==========================================

    private String requiredText(JsonNode document, String field) {

        JsonNode value = document.get(field);

        if (value == null || !value.isTextual()
                || value.asText().isBlank()) {

            throw new IllegalArgumentException(
                    "Missing or invalid required field: " + field
            );
        }

        return value.asText();
    }

    private void validateBoolean(JsonNode document, String field) {

        JsonNode value = document.get(field);

        if (value == null || !value.isBoolean()) {
            throw new IllegalArgumentException(
                    "Missing or invalid Boolean field: " + field
            );
        }
    }

    private void validateNonNegativeLong(
            JsonNode document,
            String field
    ) {

        JsonNode value = document.get(field);

        if (value == null
                || !value.isIntegralNumber()
                || !value.canConvertToLong()
                || value.asLong() < 0) {

            throw new IllegalArgumentException(
                    "Missing or invalid non-negative number: " + field
            );
        }
    }

    private void validateDate(JsonNode document, String field) {

        parseDate(document.get(field));
    }

    private Timestamp parseDate(JsonNode value) {

        if (value == null || value.isNull()) {
            throw new IllegalArgumentException(
                    "Missing timestamp value."
            );
        }

        JsonNode dateValue = value.isObject()
                ? value.get("$date")
                : value;

        if (dateValue == null || dateValue.isNull()) {
            throw new IllegalArgumentException(
                    "Invalid MongoDB date structure."
            );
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
                // Try offset date-time next.
            }

            try {
                return Timestamp.from(
                        OffsetDateTime.parse(dateText).toInstant()
                );
            } catch (DateTimeParseException ignored) {
                // Try local date-time next.
            }

            try {
                return Timestamp.valueOf(
                        LocalDateTime.parse(dateText)
                );
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException(
                        "Invalid date value: " + dateText,
                        e
                );
            }
        }

        throw new IllegalArgumentException(
                "Unsupported MongoDB date format."
        );
    }
}
