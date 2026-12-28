package org.gamehosting.platform.service;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.gamehosting.platform.dto.payment.VerifyPaymentRequest;
import org.gamehosting.platform.dto.payment.VerifyPaymentResponse;
import org.gamehosting.platform.entity.UserGameCollection;
import org.gamehosting.platform.repository.UserGameCollectionRepository;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.gamehosting.platform.dto.payment.CreateOrderRequest;
import org.gamehosting.platform.dto.payment.CreateOrderResponse;
import org.gamehosting.platform.entity.Game;
import org.gamehosting.platform.entity.Purchase;
import org.gamehosting.platform.entity.User;
import org.gamehosting.platform.repository.GameRepository;
import org.gamehosting.platform.repository.PurchaseRepository;
import org.gamehosting.platform.repository.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final RazorpayClient razorpayClient;
    private final GameRepository gameRepository;
    private final UserRepository userRepository;
    private final PurchaseRepository purchaseRepository;
    private final UserGameCollectionRepository userGameCollectionRepository;

    @Value("${razorpay.key-secret}")
    private String razorpayKeySecret;

    @Value("${razorpay.key-id}")
    private String razorpayKeyId;

    @Transactional
    public CreateOrderResponse createOrder(
            UUID userId,
            CreateOrderRequest request
    ) throws RazorpayException {

        // 1. Find game
        Game game = gameRepository.findById(request.gameId())
                .orElseThrow(() ->
                        new EntityNotFoundException("Game not found"));

        if (!game.isPremium()) {
            throw new IllegalArgumentException("Invalid game");
        }

        // 2. Validate price
        BigDecimal amount = game.getPrice();

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Invalid game price");
        }

        // Convert rupees to paise
        long amountInPaise = amount
                .movePointRight(2)
                .longValueExact();

        // 3. Find user
        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        // 4. Find existing purchase
        Purchase purchase = purchaseRepository
                .findByUser_IdAndGame_Id(userId, game.getId())
                .orElse(null);

        if (purchase != null) {

            if ("success".equals(purchase.getStatus())) {
                throw new IllegalArgumentException(
                        "Game already purchased");
            }

            // Reuse existing pending order
            if ("created".equals(purchase.getStatus())
                    && purchase.getOrderId() != null) {

                return new CreateOrderResponse(
                        purchase.getOrderId(),
                        purchase.getAmount()
                                .movePointRight(2)
                                .longValueExact(),
                        purchase.getCurrency()
                );
            }
        } else {
            purchase = new Purchase();
            purchase.setUser(user);
            purchase.setGame(game);
            purchase.setDeveloper(game.getDeveloper());
        }

        // 5. Create Razorpay order
        JSONObject orderRequest = new JSONObject();

        orderRequest.put("amount", amountInPaise);
        orderRequest.put("currency", "INR");
        orderRequest.put(
                "receipt",
                "rcpt_" + UUID.randomUUID().toString().replace("-", "")
        );

        Order order = razorpayClient.orders.create(orderRequest);

        String orderId = order.get("id");

        // 6. Calculate revenue split
        BigDecimal platformFee = amount
                .multiply(new BigDecimal("0.20"))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal developerEarning = amount.subtract(platformFee);

        // 7. Update purchase record
        purchase.setOrderId(orderId);
        purchase.setPaymentId(null);
        purchase.setAmount(amount);
        purchase.setCurrency("INR");
        purchase.setPlatformFee(platformFee);
        purchase.setDeveloperEarning(developerEarning);
        purchase.setPaymentProvider("razorpay");
        purchase.setStatus("created");

        purchaseRepository.save(purchase);

        // 8. Return order details
        return new CreateOrderResponse(
                orderId,
                amountInPaise,
                "INR"
        );
    }

    @Transactional
    public VerifyPaymentResponse verifyPayment(
            UUID userId,
            VerifyPaymentRequest request
    ) throws RazorpayException {

        // 1. Find and lock the purchase using our stored order ID
        Purchase purchase = purchaseRepository
                .findByOrderIdForUpdate(request.razorpayOrderId())
                .orElseThrow(() ->
                        new EntityNotFoundException("Purchase not found"));

        // 2. Verify ownership
        if (!purchase.getUser().getId().equals(userId)) {
            throw new AccessDeniedException(
                    "This payment order does not belong to you"
            );
        }

        // 3. Verify payment signature
        if (!verifySignature(
                purchase.getOrderId(),
                request.razorpayPaymentId(),
                request.razorpaySignature()
        )) {
            throw new IllegalArgumentException("Invalid signature");
        }

        // 4. Handle duplicate verification
        if ("success".equals(purchase.getStatus())) {

            if (request.razorpayPaymentId().equals(purchase.getPaymentId())) {
                return new VerifyPaymentResponse(true);
            }

            throw new IllegalArgumentException(
                    "Purchase has already been completed with another payment"
            );
        }

        // 5. Only allow verification of pending purchases
        if (!"created".equals(purchase.getStatus())) {
            throw new IllegalStateException(
                    "Purchase is not in a verifiable state"
            );
        }

        // 6. Make sure this payment ID is not associated with another purchase
        Optional<Purchase> existingPayment =
                purchaseRepository.findByPaymentId(
                        request.razorpayPaymentId()
                );

        if (existingPayment.isPresent()
                && !existingPayment.get().getId().equals(purchase.getId())) {
            throw new IllegalArgumentException(
                    "Payment has already been used"
            );
        }

        // 7. Fetch payment details directly from Razorpay
        com.razorpay.Payment payment =
                razorpayClient.payments.fetch(request.razorpayPaymentId());

        String paymentOrderId = payment.get("order_id");
        String paymentStatus = payment.get("status");
        String paymentCurrency = payment.get("currency");
        Number paymentAmount = payment.get("amount");

        // 8. Confirm payment belongs to this order
        if (!purchase.getOrderId().equals(paymentOrderId)) {
            throw new IllegalArgumentException(
                    "Payment does not belong to this order"
            );
        }

        // 9. Confirm captured status
        if (!"captured".equals(paymentStatus)) {
            throw new IllegalStateException(
                    "Payment has not been captured"
            );
        }

        // 10. Confirm amount and currency
        long expectedAmount = purchase.getAmount()
                .movePointRight(2)
                .longValueExact();

        if (paymentAmount == null
                || paymentAmount.longValue() != expectedAmount) {
            throw new IllegalArgumentException(
                    "Payment amount does not match purchase amount"
            );
        }

        if (!purchase.getCurrency().equals(paymentCurrency)) {
            throw new IllegalArgumentException(
                    "Payment currency does not match purchase currency"
            );
        }

        // 11. Update purchase
        purchase.setPaymentId(request.razorpayPaymentId());
        purchase.setStatus("success");

        purchaseRepository.save(purchase);

        // 12. Add game to purchased collection
        UserGameCollection.CollectionType collectionType =
                UserGameCollection.CollectionType.PURCHASED;

        boolean alreadyAdded = userGameCollectionRepository
                .existsByUser_IdAndGame_IdAndCollectionType(
                        userId,
                        purchase.getGame().getId(),
                        collectionType
                );

        if (!alreadyAdded) {
            UserGameCollection collection = new UserGameCollection();
            collection.setUser(purchase.getUser());
            collection.setGame(purchase.getGame());
            collection.setCollectionType(collectionType);

            userGameCollectionRepository.save(collection);
        }

        // 13. Increase game revenue
        gameRepository.incrementRevenue(
                purchase.getGame().getId(),
                purchase.getAmount()
        );

        return new VerifyPaymentResponse(true);
    }

    private boolean verifySignature(
            String orderId,
            String paymentId,
            String receivedSignature
    ) {
        try {
            String payload = orderId + "|" + paymentId;

            javax.crypto.Mac mac =
                    javax.crypto.Mac.getInstance("HmacSHA256");

            javax.crypto.spec.SecretKeySpec secretKey =
                    new javax.crypto.spec.SecretKeySpec(
                            razorpayKeySecret.getBytes(
                                    java.nio.charset.StandardCharsets.UTF_8
                            ),
                            "HmacSHA256"
                    );

            mac.init(secretKey);

            byte[] digest = mac.doFinal(
                    payload.getBytes(
                            java.nio.charset.StandardCharsets.UTF_8
                    )
            );

            StringBuilder expectedSignature = new StringBuilder();

            for (byte b : digest) {
                expectedSignature.append(
                        String.format("%02x", b & 0xff)
                );
            }

            return java.security.MessageDigest.isEqual(
                    expectedSignature.toString().getBytes(
                            java.nio.charset.StandardCharsets.UTF_8
                    ),
                    receivedSignature.getBytes(
                            java.nio.charset.StandardCharsets.UTF_8
                    )
            );

        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(
                    "Could not verify payment signature", e
            );
        }
    }
}