
package org.gamehosting.migration.mapper;

import com.fasterxml.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class IdMappingService {

    private final Map<String, UUID> mappings = new HashMap<>();

    /**
     * Register all MongoDB document IDs belonging to a collection.
     */
    public void registerCollection(
            String collectionName,
            List<JsonNode> documents
    ) {

        for (JsonNode document : documents) {

            String mongoId = extractObjectId(document.get("_id"));

            if (mongoId == null) {
                throw new IllegalArgumentException(
                        "Invalid MongoDB ID in collection: " + collectionName
                );
            }

            String key = createKey(collectionName, mongoId);

            UUID generatedId = generateUuid(collectionName, mongoId);

            UUID existing = mappings.putIfAbsent(key, generatedId);

            if (existing != null) {
                throw new IllegalStateException(
                        "Duplicate MongoDB ID found in "
                                + collectionName + ": " + mongoId
                );
            }
        }
    }

    /**
     * Retrieve the PostgreSQL UUID for a MongoDB ObjectId.
     */
    public UUID getUuid(String collectionName, String mongoId) {

        String key = createKey(collectionName, mongoId);

        UUID uuid = mappings.get(key);

        if (uuid == null) {
            throw new IllegalArgumentException(
                    "No UUID mapping found for "
                            + collectionName + ": " + mongoId
            );
        }

        return uuid;
    }

    /**
     * Generate a deterministic UUID.
     */
    private UUID generateUuid(String collectionName, String mongoId) {

        String value =
                "GameHostingPlatform:"
                        + collectionName
                        + ":"
                        + mongoId;

        return UUID.nameUUIDFromBytes(
                value.getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * Extract MongoDB ObjectId from Extended JSON.
     */
    public String extractObjectId(JsonNode node) {

        if (node == null || node.isNull()) {
            return null;
        }

        if (node.isObject() && node.has("$oid")) {
            return node.get("$oid").asText();
        }

        if (node.isTextual()) {
            return node.asText();
        }

        throw new IllegalArgumentException(
                "Unsupported MongoDB ObjectId format: " + node
        );
    }

    private String createKey(String collectionName, String mongoId) {
        return collectionName + ":" + mongoId;
    }

    public int getMappingCount() {
        return mappings.size();
    }

    public boolean hasMapping(String collectionName, String mongoId) {
        return mappings.containsKey(createKey(collectionName, mongoId));
    }
}
