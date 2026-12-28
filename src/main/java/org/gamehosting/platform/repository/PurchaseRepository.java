package org.gamehosting.platform.repository;

import jakarta.persistence.LockModeType;
import org.gamehosting.platform.entity.Purchase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PurchaseRepository extends JpaRepository<Purchase, UUID> {

    Optional<Purchase> findByUser_IdAndGame_Id(UUID userId, UUID gameId);

    Optional<Purchase> findByUser_IdAndGame_IdAndStatus(
            UUID userId,
            UUID gameId,
            String status
    );

    boolean existsByUser_IdAndGame_Id(UUID userId, UUID gameId);

    List<Purchase> findByUser_Id(UUID userId);

    List<Purchase> findByDeveloper_Id(UUID developerId);

    List<Purchase> findByGame_Id(UUID gameId);

    Optional<Purchase> findByOrderId(String orderId);

    Optional<Purchase> findByPaymentId(String paymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Purchase p WHERE p.orderId = :orderId")
    Optional<Purchase> findByOrderIdForUpdate(
            @Param("orderId") String orderId
    );
}