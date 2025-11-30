package com.LotusCapital.payment_service.service;

import com.LotusCapital.payment_service.dto.CheckoutSessionResponse;
import com.LotusCapital.payment_service.dto.PaymentTransactionResponse;
import com.LotusCapital.payment_service.entities.PaymentStatus;
import com.LotusCapital.payment_service.entities.PaymentTransaction;
import com.LotusCapital.payment_service.model.Plan;
import com.LotusCapital.payment_service.repository.PaymentTransactionRepository;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.List;


@Service
@Slf4j
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final PlanCatalog planCatalog;

    @Value("${stripe.api.key}")
    private String stripeApiKey;

    @Value("${stripe.success.url}")
    private String successUrl;

    @Value("${stripe.cancel.url}")
    private String cancelUrl;


    // initalisation du cle de stripe aus
    @PostConstruct
    public void init() {
        Stripe.apiKey = stripeApiKey;
    }

    @Transactional
    public CheckoutSessionResponse createCheckoutSession(UUID userId, String planId) throws StripeException {
        log.info("[v0] Creating checkout session for userId: {}, planId: {}", userId, planId);

        // 1. Récupération et Validation du Plan (Règle Métier)
        Plan plan = planCatalog.getPlan(planId)
                .orElseThrow(() -> new IllegalArgumentException("Plan invalide : " + planId));


        log.info("[v0] Plan found: {}, amount: {} {}", planId, plan.getAmount(), plan.getCurrency());


            // STEP 1: Creer la transaction
            PaymentTransaction transaction =  PaymentTransaction.builder()
                    .transactionId(UUID.randomUUID())
                    .userId(userId)
                    .planId(planId)
                    .amount(plan.getAmount())
                    .currency(plan.getCurrency())
                    .status(PaymentStatus.PENDING)
                    //J'ai fait ce UUID.randomUUID().toString() pour le cas ou la creation de session stripe echoue apres la creation de la transaction par deux utilisateurs au mm temp
                    .stripeSessionId("TEMP_" + UUID.randomUUID()).build();

            paymentTransactionRepository.save(transaction);
            log.info("[v0] Transaction created with ID: {}", transaction.getTransactionId());

            // STEP 2: Créer la session Stripe
            // Conversion BigDecimal -> Long (Cents)
            long amountInCents = plan.getAmount().multiply(new BigDecimal("100")).longValueExact();

            SessionCreateParams params = SessionCreateParams.builder()
                    .addPaymentMethodType(SessionCreateParams.PaymentMethodType.CARD)
                    .setMode(SessionCreateParams.Mode.PAYMENT)
                    .setSuccessUrl(successUrl + "?session_id={CHECKOUT_SESSION_ID}")
                    .setCancelUrl(cancelUrl)
                    .setClientReferenceId(transaction.getTransactionId().toString())
                    .putMetadata("user_id", userId.toString())
                    .putMetadata("plan_id", planId)
                    .addLineItem(
                            SessionCreateParams.LineItem.builder()
                                    .setQuantity(1L)
                                    .setPriceData(
                                            SessionCreateParams.LineItem.PriceData.builder()
                                                    .setCurrency(plan.getCurrency())
                                                    .setUnitAmount(amountInCents)
                                                    .setProductData(
                                                            SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                                                    .setName("Plan: " + plan.getName())
                                                                    .setDescription("Premium plan subscription")
                                                                    .build())
                                                    .build())
                                    .build())
                    .build();

            // 4. Appel Externe (Point de latence)
            Session session = Session.create(params);
            log.info("[v0] Stripe session created: {}", transaction.getTransactionId() ,session.getId());

            // STEP 3: Mettre à jour la transaction avec stripe_session_id
            transaction.setStripeSessionId(session.getId());
            paymentTransactionRepository.save(transaction);

            log.debug("[v0] Transaction updated with stripe_session_id: {}", session.getId());

            return new CheckoutSessionResponse(
                    session.getUrl(),
                    transaction.getTransactionId().toString(),
                    session.getId());
    }


    public List<PaymentTransactionResponse> getTransactionsByUserId(UUID userId) {
        log.debug("[v0] Retrieving transactions for userId: {}", userId);

        return paymentTransactionRepository.findAllByUserId(userId).stream()
                .map(tx -> new PaymentTransactionResponse(
                        tx.getTransactionId().toString(),
                        tx.getStatus().name(),
                        tx.getPlanId(),
                        tx.getAmount(),
                        tx.getCurrency(),
                        tx.getCreatedAt(),
                        tx.getUpdatedAt().toString()))
                .collect(Collectors.toList());
    }
}
