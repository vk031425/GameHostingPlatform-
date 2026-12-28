
package org.gamehosting.migration;

import com.fasterxml.jackson.databind.JsonNode;

import org.gamehosting.migration.config.DatabaseConfig;
import org.gamehosting.migration.reader.MongoJsonReader;
import org.gamehosting.migration.mapper.IdMappingService;
import org.gamehosting.migration.service.PurchaseMigrationService;
import org.gamehosting.migration.service.UserGameCollectionMigrationService;

import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class MigrationApplication {

    public static void main(String[] args) {

        System.out.println("====================================");
        System.out.println(" GameHostingPlatform Migration Tool");
        System.out.println("====================================");

        try (Connection connection = DatabaseConfig.getConnection()) {

            System.out.println("Neon PostgreSQL: Connected!");

            MongoJsonReader reader = new MongoJsonReader();

            Map<String, List<JsonNode>> collections =
                    new LinkedHashMap<>();

            // ==========================================
            // READ MONGODB EXPORTS
            // ==========================================

            collections.put(
                    "users",
                    reader.readCollection("data/users.json")
            );

            collections.put(
                    "games",
                    reader.readCollection("data/games.json")
            );

            collections.put(
                    "comments",
                    reader.readCollection("data/comments.json")
            );

            collections.put(
                    "purchases",
                    reader.readCollection("data/purchases.json")
            );

            // ==========================================
            // REGISTER DOCUMENT ID MAPPINGS
            // ==========================================

            IdMappingService idMappingService =
                    new IdMappingService();

            for (Map.Entry<String, List<JsonNode>> entry
                    : collections.entrySet()) {

                idMappingService.registerCollection(
                        entry.getKey(),
                        entry.getValue()
                );

                System.out.println(
                        entry.getKey()
                                + " IDs registered: "
                                + entry.getValue().size()
                );
            }

            System.out.println("------------------------------------");

            System.out.println(
                    "Total document ID mappings: "
                            + idMappingService.getMappingCount()
            );

            // Display one example mapping.
            JsonNode firstUser =
                    collections.get("users").get(0);

            String mongoUserId =
                    idMappingService.extractObjectId(
                            firstUser.get("_id")
                    );

            UUID postgresUserId =
                    idMappingService.getUuid(
                            "users",
                            mongoUserId
                    );

            System.out.println("Example ID mapping:");
            System.out.println("MongoDB ID: " + mongoUserId);
            System.out.println("PostgreSQL UUID: " + postgresUserId);

            System.out.println("------------------------------------");
            System.out.println("ID mapping completed successfully!");

            // ==========================================
            // USER MIGRATION - ALREADY COMPLETED
            // ==========================================

            System.out.println("\n========== USER MIGRATION ==========");
            System.out.println("User migration already completed.");
            System.out.println("Skipping user insertion.");

            // ==========================================
            // GAME MIGRATION - ALREADY COMPLETED
            // ==========================================

            System.out.println("\n========== GAME MIGRATION ==========");
            System.out.println("Game migration already completed.");
            System.out.println("Skipping game insertion.");

            // ==========================================
            // COMMENT MIGRATION - ALREADY COMPLETED
            // ==========================================

            System.out.println("\n========== COMMENT MIGRATION ==========");
            System.out.println("Comment migration already completed.");
            System.out.println("Skipping comment insertion.");

            // ==========================================
            // PURCHASE VALIDATION
            // ==========================================

            PurchaseMigrationService purchaseMigrationService =
                    new PurchaseMigrationService(idMappingService);

            System.out.println("\n========== PURCHASE VALIDATION ==========");

            purchaseMigrationService.validatePurchases(
                    collections.get("purchases")
            );

            System.out.println("Purchase migration already completed.");
            System.out.println("Skipping purchase insertion.");

            // ==========================================
            // USER GAME COLLECTION VALIDATION
            // ==========================================

            UserGameCollectionMigrationService collectionMigrationService =
                    new UserGameCollectionMigrationService(idMappingService);

            System.out.println(
                    "\n========== USER GAME COLLECTION VALIDATION =========="
            );

            collectionMigrationService.validateCollections(
                    collections.get("users")
            );

            // ==========================================
            // USER GAME COLLECTION MIGRATION
            // ==========================================

            System.out.println(
                    "\n========== USER GAME COLLECTION MIGRATION =========="
            );

            collectionMigrationService.migrateCollections(
                    connection,
                    collections.get("users")
            );

            // ==========================================
            // COMPLETION
            // ==========================================

            System.out.println("------------------------------------");
            System.out.println(
                    "All database migrations completed successfully!"
            );
            System.out.println("------------------------------------");

        } catch (Exception e) {

            System.err.println("Migration failed!");
            e.printStackTrace();

            System.exit(1);
        }
    }
}
