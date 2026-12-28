
package org.gamehosting.migration.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.gamehosting.migration.mapper.IdMappingService;

import java.math.BigDecimal;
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

public class PurchaseMigrationService {

    private final IdMappingService idMappingService;

    public PurchaseMigrationService(IdMappingService idMappingService) {
        this.idMappingService = idMappingService;
    }

    // ==========================================
    // VALIDATION
    // ==========================================

    public void validatePurchases(List<JsonNode> purchases) {

        if (purchases == null || purchases.isEmpty()) {
            throw new IllegalArgumentException(
                    "Purchases collection is empty."
            );
        }

        Set<String> purchaseIds = new HashSet<>();
        Set<String> userGamePairs = new HashSet<>();

        int orphanGames = 0;

        for (JsonNode purchase : purchases) {

            // ----------------------------------
            // Purchase ID
            // ----------------------------------

            String mongoPurchaseId = extractRequiredId(
                    purchase.get("_id"),
                    "purchase _id"
            );

            if (!purchaseIds.add(mongoPurchaseId)) {
                throw new IllegalArgumentException(
                        "Duplicate purchase ID: " + mongoPurchaseId
                );
            }

            UUID purchaseId =
                    idMappingService.getUuid(
                            "purchases",
                            mongoPurchaseId
                    );

            if (purchaseId == null) {
                throw new IllegalArgumentException(
                        "Purchase ID mapping not found: "
                                + mongoPurchaseId
                );
            }

            // ----------------------------------
            // User reference
            // ----------------------------------

            String userMongoId = extractRequiredId(
                    purchase.get("userId"),
                    "userId in purchase " + mongoPurchaseId
            );

            UUID userId =
                    idMappingService.getUuid("users", userMongoId);

            if (userId == null) {
                throw new IllegalArgumentException(
                        "Purchase user mapping not found: "
                                + userMongoId
                );
            }

            // ----------------------------------
            // Game reference
            // ----------------------------------

            String gameMongoId = extractRequiredId(
                    purchase.get("gameId"),
                    "gameId in purchase " + mongoPurchaseId
            );

            UUID gameId = findGameUuid(gameMongoId);

            if (gameId == null) {

                orphanGames++;

                System.out.println(
                        "Orphan game reference detected in purchase: "
                                + gameMongoId
                                + " (will preserve as legacy ID)"
                );
            }

            // ----------------------------------
            // Developer reference
            // ----------------------------------

            String developerMongoId = extractRequiredId(
                    purchase.get("developerId"),
                    "developerId in purchase " + mongoPurchaseId
            );

            UUID developerId =
                    idMappingService.getUuid(
                            "users",
                            developerMongoId
                    );

            if (developerId == null) {
                throw new IllegalArgumentException(
                        "Purchase developer mapping not found: "
                                + developerMongoId
                );
            }

            // ----------------------------------
            // Unique user-game combination
            // ----------------------------------

            String userGameKey = userMongoId + ":" + gameMongoId;

            if (!userGamePairs.add(userGameKey)) {
                throw new IllegalArgumentException(
                        "Duplicate purchase for the same user and game: "
                                + userGameKey
                );
            }

            // ----------------------------------
            // Order ID
            // ----------------------------------

            validateOptionalText(
                    purchase,
                    "orderId",
                    255
            );

            // ----------------------------------
            // Payment ID
            // ----------------------------------

            validateOptionalText(
                    purchase,
                    "paymentId",
                    255
            );

            // ----------------------------------
            // Amount
            // ----------------------------------

            BigDecimal amount = requiredDecimal(
                    purchase,
                    "amount"
            );

            validateDecimal(
                    amount,
                    "amount",
                    false
            );

            // ----------------------------------
            // Currency
            // ----------------------------------

            String currency = optionalText(
                    purchase,
                    "currency",
                    "INR"
            );

            checkMaxLength(currency, 10, "currency");

            // ----------------------------------
            // Platform fee
            // ----------------------------------

            JsonNode platformFeeNode = purchase.get("platformFee");

            if (platformFeeNode != null && !platformFeeNode.isNull()) {

                BigDecimal platformFee = requiredDecimal(
                        purchase,
                        "platformFee"
                );

                validateDecimal(
                        platformFee,
                        "platformFee",
                        false
                );
            }

            // ----------------------------------
            // Developer earning
            // ----------------------------------

            JsonNode developerEarningNode =
                    purchase.get("developerEarning");

            if (developerEarningNode != null
                    && !developerEarningNode.isNull()) {

                BigDecimal developerEarning = requiredDecimal(
                        purchase,
                        "developerEarning"
                );

                validateDecimal(
                        developerEarning,
                        "developerEarning",
                        false
                );
            }

            // ----------------------------------
            // Payment provider
            // ----------------------------------

            String paymentProvider = optionalText(
                    purchase,
                    "paymentProvider",
                    "razorpay"
            );

            checkMaxLength(
                    paymentProvider,
                    50,
                    "paymentProvider"
            );

            // ----------------------------------
            // Status
            // ----------------------------------

            String status = optionalText(
                    purchase,
                    "status",
                    "created"
            );

            if (!Set.of(
                    "created",
                    "success",
                    "failed",
                    "refunded"
            ).contains(status)) {

                throw new IllegalArgumentException(
                        "Invalid purchase status: " + status
                );
            }

            // ----------------------------------
            // Refunded timestamp
            // ----------------------------------

            JsonNode refundedAt = purchase.get("refundedAt");

            if (refundedAt != null && !refundedAt.isNull()) {
                parseTimestamp(refundedAt);
            }

            // ----------------------------------
            // Created and updated timestamps
            // ----------------------------------

            parseTimestamp(
                    requiredNode(purchase, "createdAt")
            );

            parseTimestamp(
                    requiredNode(purchase, "updatedAt")
            );
        }

        // ======================================
        // VALIDATION SUMMARY
        // ======================================

        System.out.println("--------------------------------");
        System.out.println("Purchase validation successful");
        System.out.println("Total purchases: " + purchases.size());
        System.out.println("Orphan game references: " + orphanGames);
        System.out.println("Purchase validation completed!");
    }

    // ==========================================
    // MIGRATION
    // ==========================================

    public void migratePurchases(
            Connection connection,
            List<JsonNode> purchases
    ) throws SQLException {

        validatePurchases(purchases);

        boolean previousAutoCommit = connection.getAutoCommit();

        try {

            connection.setAutoCommit(false);

            // ----------------------------------
            // Ensure target table is empty
            // ----------------------------------

            ensureTableEmpty(connection, "purchases");

            // ----------------------------------
            // SQL statement
            // ----------------------------------

            String insertPurchaseSql = """
                    INSERT INTO purchases (
                        id,
                        user_id,
                        game_id,
                        legacy_game_id,
                        developer_id,
                        order_id,
                        payment_id,
                        amount,
                        currency,
                        platform_fee,
                        developer_earning,
                        payment_provider,
                        status,
                        refunded_at,
                        created_at,
                        updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;

            int purchasesInserted = 0;

            // ==================================
            // INSERT PURCHASES
            // ==================================

            try (PreparedStatement statement =
                         connection.prepareStatement(insertPurchaseSql)) {

                for (JsonNode purchase : purchases) {

                    // ----------------------------------
                    // IDs
                    // ----------------------------------

                    String mongoPurchaseId = extractRequiredId(
                            purchase.get("_id"),
                            "purchase _id"
                    );

                    UUID purchaseId =
                            idMappingService.getUuid(
                                    "purchases",
                                    mongoPurchaseId
                            );

                    String userMongoId = extractRequiredId(
                            purchase.get("userId"),
                            "purchase userId"
                    );

                    UUID userId =
                            idMappingService.getUuid(
                                    "users",
                                    userMongoId
                            );

                    String gameMongoId = extractRequiredId(
                            purchase.get("gameId"),
                            "purchase gameId"
                    );

                    UUID gameId = findGameUuid(gameMongoId);

                    String developerMongoId = extractRequiredId(
                            purchase.get("developerId"),
                            "purchase developerId"
                    );

                    UUID developerId =
                            idMappingService.getUuid(
                                    "users",
                                    developerMongoId
                            );

                    // ----------------------------------
                    // Set ID fields
                    // ----------------------------------

                    statement.setObject(1, purchaseId);
                    statement.setObject(2, userId);

                    // ----------------------------------
                    // Game ID or legacy game ID
                    // ----------------------------------

                    if (gameId != null) {

                        statement.setObject(3, gameId);
                        statement.setNull(4, Types.VARCHAR);

                    } else {

                        statement.setNull(3, Types.OTHER);
                        statement.setString(4, gameMongoId);
                    }

                    statement.setObject(5, developerId);

                    // ----------------------------------
                    // Order ID
                    // ----------------------------------

                    setNullableString(
                            statement,
                            6,
                            purchase.get("orderId")
                    );

                    // ----------------------------------
                    // Payment ID
                    // ----------------------------------

                    setNullableString(
                            statement,
                            7,
                            purchase.get("paymentId")
                    );

                    // ----------------------------------
                    // Amount
                    // ----------------------------------

                    statement.setBigDecimal(
                            8,
                            requiredDecimal(purchase, "amount")
                    );

                    // ----------------------------------
                    // Currency
                    // ----------------------------------

                    statement.setString(
                            9,
                            optionalText(
                                    purchase,
                                    "currency",
                                    "INR"
                            )
                    );

                    // ----------------------------------
                    // Platform fee
                    // ----------------------------------

                    setNullableDecimal(
                            statement,
                            10,
                            purchase.get("platformFee")
                    );

                    // ----------------------------------
                    // Developer earning
                    // ----------------------------------

                    setNullableDecimal(
                            statement,
                            11,
                            purchase.get("developerEarning")
                    );

                    // ----------------------------------
                    // Payment provider
                    // ----------------------------------

                    statement.setString(
                            12,
                            optionalText(
                                    purchase,
                                    "paymentProvider",
                                    "razorpay"
                            )
                    );

                    // ----------------------------------
                    // Status
                    // ----------------------------------

                    statement.setString(
                            13,
                            optionalText(
                                    purchase,
                                    "status",
                                    "created"
                            )
                    );

                    // ----------------------------------
                    // Refunded timestamp
                    // ----------------------------------

                    JsonNode refundedAt = purchase.get("refundedAt");

                    if (refundedAt == null || refundedAt.isNull()) {

                        statement.setNull(14, Types.TIMESTAMP);

                    } else {

                        statement.setTimestamp(
                                14,
                                Timestamp.valueOf(
                                        parseTimestamp(refundedAt)
                                )
                        );
                    }

                    // ----------------------------------
                    // Created timestamp
                    // ----------------------------------

                    statement.setTimestamp(
                            15,
                            Timestamp.valueOf(
                                    parseTimestamp(
                                            purchase.get("createdAt")
                                    )
                            )
                    );

                    // ----------------------------------
                    // Updated timestamp
                    // ----------------------------------

                    statement.setTimestamp(
                            16,
                            Timestamp.valueOf(
                                    parseTimestamp(
                                            purchase.get("updatedAt")
                                    )
                            )
                    );

                    statement.addBatch();
                    purchasesInserted++;
                }

                statement.executeBatch();
            }

            // ==================================
            // COMMIT
            // ==================================

            connection.commit();

            System.out.println("--------------------------------");
            System.out.println("Purchase migration completed!");
            System.out.println(
                    "Purchases inserted: " + purchasesInserted
            );
            System.out.println("--------------------------------");

        } catch (Exception e) {

            try {
                connection.rollback();
            } catch (SQLException rollbackException) {
                e.addSuppressed(rollbackException);
            }

            throw new SQLException(
                    "Purchase migration failed. Transaction rolled back.",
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

            // Missing mapping means orphan game.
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

    private BigDecimal requiredDecimal(
            JsonNode document,
            String field
    ) {

        JsonNode value = requiredNode(document, field);

        if (!value.isNumber()) {
            throw new IllegalArgumentException(
                    "Field " + field + " must be numeric."
            );
        }

        return value.decimalValue();
    }

    private void validateDecimal(
            BigDecimal value,
            String field,
            boolean allowNegative
    ) {

        if (!allowNegative && value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    field + " cannot be negative."
            );
        }

        BigDecimal normalized = value.stripTrailingZeros();

        if (normalized.scale() > 2 || normalized.precision() > 12) {
            throw new IllegalArgumentException(
                    field + " exceeds NUMERIC(12,2): " + value
            );
        }
    }

    private void validateOptionalText(
            JsonNode document,
            String field,
            int maxLength
    ) {

        JsonNode value = document.get(field);

        if (value == null || value.isNull()) {
            return;
        }

        if (!value.isTextual()) {
            throw new IllegalArgumentException(
                    "Invalid text field: " + field
            );
        }

        checkMaxLength(
                value.asText(),
                maxLength,
                field
        );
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

    private void checkMaxLength(
            String value,
            int maxLength,
            String field
    ) {

        if (value.length() > maxLength) {
            throw new IllegalArgumentException(
                    field + " exceeds maximum length of "
                            + maxLength + " characters."
            );
        }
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
                        "Expected text at parameter " + index
                );
            }

            statement.setString(index, value.asText());
        }
    }

    private void setNullableDecimal(
            PreparedStatement statement,
            int index,
            JsonNode value
    ) throws SQLException {

        if (value == null || value.isNull()) {

            statement.setNull(index, Types.NUMERIC);

        } else {

            if (!value.isNumber()) {
                throw new IllegalArgumentException(
                        "Expected numeric value at parameter " + index
                );
            }

            statement.setBigDecimal(
                    index,
                    value.decimalValue()
            );
        }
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
