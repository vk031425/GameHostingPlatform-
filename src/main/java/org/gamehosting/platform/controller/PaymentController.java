package org.gamehosting.platform.controller;

import com.razorpay.RazorpayException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.gamehosting.platform.dto.payment.CreateOrderRequest;
import org.gamehosting.platform.dto.payment.CreateOrderResponse;
import org.gamehosting.platform.dto.payment.VerifyPaymentRequest;
import org.gamehosting.platform.dto.payment.VerifyPaymentResponse;
import org.gamehosting.platform.service.PaymentService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/create-order")
    public ResponseEntity<CreateOrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            Authentication authentication
    ) throws RazorpayException {

        UUID userId = UUID.fromString(authentication.getName());

        CreateOrderResponse response =
                paymentService.createOrder(userId, request);

        return ResponseEntity.ok(response);
    }

    @PostMapping("/verify")
    public ResponseEntity<VerifyPaymentResponse> verifyPayment(
            @Valid @RequestBody VerifyPaymentRequest request,
            Authentication authentication
    ) throws RazorpayException {

        UUID userId = UUID.fromString(authentication.getName());

        VerifyPaymentResponse response =
                paymentService.verifyPayment(userId, request);

        return ResponseEntity.ok(response);
    }
}