package com.LotusCapital.payment_service.controller;

import com.LotusCapital.payment_service.dto.CheckoutSessionResponse;
import com.LotusCapital.payment_service.dto.PaymentInitiationRequest;
import com.LotusCapital.payment_service.dto.PaymentTransactionResponse;
import com.LotusCapital.payment_service.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.UUID;


@RestController
@RequestMapping("/internal/payments")
public class PaymentController {

    private static final Logger logger = LoggerFactory.getLogger(PaymentController.class);
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/")
    public ResponseEntity<?> health() {
        logger.debug("[v0] Health check called");
        Map<String, String> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "Payment Service");
        response.put("version", "1.0.0-Sprint1");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/create-checkout-session")
    public ResponseEntity<?> createCheckoutSession(
            @RequestHeader(value = "X-User-ID") UUID userId,
            @Valid @RequestBody PaymentInitiationRequest request) {

        try {
            logger.debug("[v0] Creating checkout session for user: {} with plan: {}", userId, request.getPlanId());

            CheckoutSessionResponse response = paymentService.createCheckoutSession(userId, request.getPlanId());

            logger.info("[v0] Checkout session created successfully. TransactionId: {}", response.getTransactionId());
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            logger.error("[v0] Invalid plan: {}", request.getPlanId());
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);

        } catch (Exception e) {
            logger.error("[v0] Error creating checkout session", e);
            Map<String, String> error = new HashMap<>();
            error.put("error", "Failed to create checkout session: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    @GetMapping("/users/{userId}/transactions")
    public ResponseEntity<?> getTransactionsByUserId(@PathVariable UUID userId) {
        try {
            logger.debug("[v0] Fetching transactions for userId: {}", userId);
            List<PaymentTransactionResponse> transactions = paymentService.getTransactionsByUserId(userId);

            if (transactions != null && !transactions.isEmpty()) {
                logger.info("[v0] Transactions found for userId: {} (count={})", userId, transactions.size());
                return ResponseEntity.ok(transactions);
            } else {
                logger.warn("[v0] No transactions found for userId: {}", userId);
                Map<String, String> error = new HashMap<>();
                error.put("error", "No transactions found for userId: " + userId);
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
            }

        } catch (Exception e) {
            logger.error("[v0] Error fetching transactions for userId: {}", userId, e);
            Map<String, String> error = new HashMap<>();
            error.put("error", "Failed to fetch transactions: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
}
