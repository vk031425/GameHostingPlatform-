
package org.gamehosting.migration.reader;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class MongoJsonReader {

    private final ObjectMapper objectMapper = new ObjectMapper();

    public List<JsonNode> readCollection(String filePath)
            throws IOException {

        Path path = Path.of(filePath);

        if (!path.toFile().exists()) {
            throw new IOException(
                    "MongoDB export file not found: " + path.toAbsolutePath()
            );
        }

        JsonNode root = objectMapper.readTree(path.toFile());

        if (root == null || root.isNull()) {
            throw new IOException("Export file is empty: " + filePath);
        }

        List<JsonNode> documents = new ArrayList<>();

        // MongoDB Compass full collection JSON export.
        if (root.isArray()) {

            for (JsonNode document : root) {
                validateDocument(document);
                documents.add(document);
            }

        } else if (root.isObject()) {

            // Also support a single-document JSON export.
            validateDocument(root);
            documents.add(root);

        } else {

            throw new IOException(
                    "Unsupported JSON structure in: " + filePath
            );
        }

        return documents;
    }

    private void validateDocument(JsonNode document)
            throws IOException {

        if (!document.isObject()) {
            throw new IOException(
                    "Collection contains a non-object document."
            );
        }

        JsonNode id = document.get("_id");

        if (id == null || id.isNull()) {
            throw new IOException(
                    "MongoDB document is missing its _id field."
            );
        }

    }
}
