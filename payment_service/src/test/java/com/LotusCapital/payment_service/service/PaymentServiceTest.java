package com.LotusCapital.payment_service.service;

import com.LotusCapital.payment_service.dto.CheckoutSessionResponse;
import com.LotusCapital.payment_service.dto.PaymentTransactionResponse;
import com.LotusCapital.payment_service.entities.PaymentStatus;
import com.LotusCapital.payment_service.entities.PaymentTransaction;
import com.LotusCapital.payment_service.model.Plan;
import com.LotusCapital.payment_service.repository.PaymentTransactionRepository;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentTransactionRepository repository;

    @Mock
    private PlanCatalog planCatalog;

    @InjectMocks
    private PaymentService paymentService;

    // Données de test constantes
    private final UUID userId = UUID.randomUUID();
    private final String planId = "PRO_MONTHLY";

    @BeforeEach
    void setUp() {
        // 1. On injecte manuellement les valeurs du fichier .properties
        // (Car on est en test unitaire pur, Spring ne lit pas le fichier)
        ReflectionTestUtils.setField(paymentService, "stripeApiKey", "sk_test_fake_123");
        ReflectionTestUtils.setField(paymentService, "successUrl", "http://localhost/success");
        ReflectionTestUtils.setField(paymentService, "cancelUrl", "http://localhost/cancel");

        // 2. On déclenche l'init pour passer la clé à la classe Stripe
        paymentService.init();
    }

    @Test
    void createCheckoutSession_ShouldSuccess_WhenPlanIsValid() throws StripeException {
        // --- ARRANGE ---
        // 1. Préparer le Plan (Mock du catalogue)
        Plan mockPlan = Plan.builder()
                .planId(planId)
                .amount(new BigDecimal("89.99"))
                .currency("usd")
                .name("Pro Monthly")
                .description("Desc")
                .build();

        // On dit au catalogue : "Si on te demande PRO_MONTHLY, donne ce plan"
        when(planCatalog.getPlan(planId)).thenReturn(Optional.of(mockPlan));

        // 2. Préparer le Repository
        // Quand on sauvegarde, on simule que la DB a généré un ID si besoin
        when(repository.save(any(PaymentTransaction.class))).thenAnswer(invocation -> {
            PaymentTransaction t = invocation.getArgument(0);
            if (t.getTransactionId() == null) {
                t.setTransactionId(UUID.randomUUID());
            }
            return t;
        });

        // 3. MOCK STATIC STRIPE (Le point critique)
        try (MockedStatic<Session> sessionMock = Mockito.mockStatic(Session.class)) {
            // On crée une fausse session Stripe
            Session mockStripeSession = mock(Session.class);
            when(mockStripeSession.getId()).thenReturn("cs_test_stripe_id_123");
            when(mockStripeSession.getUrl()).thenReturn("https://stripe.com/pay/fake");

            // On intercepte l'appel statique Session.create(...)
            sessionMock.when(() -> Session.create(any(SessionCreateParams.class)))
                    .thenReturn(mockStripeSession);

            // --- ACT ---
            CheckoutSessionResponse response = paymentService.createCheckoutSession(userId, planId);

            // --- ASSERT ---
            assertNotNull(response);
            assertEquals("https://stripe.com/pay/fake", response.getUrl());
            assertEquals("cs_test_stripe_id_123", response.getStripeSessionId());
            assertNotNull(response.getTransactionId());

            // Vérifie que save() a été appelé 2 fois (Init + Update)
            verify(repository, times(2)).save(any(PaymentTransaction.class));
        }
    }

    @Test
    void createCheckoutSession_ShouldThrowException_WhenPlanInvalid() {
        // --- ARRANGE ---
        when(planCatalog.getPlan("BAD_PLAN")).thenReturn(Optional.empty());

        // --- ACT & ASSERT ---
        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            paymentService.createCheckoutSession(userId, "BAD_PLAN");
        });

        assertTrue(exception.getMessage().contains("Plan invalide"));
        // Vérifie qu'on n'a pas appelé la base de données
        verify(repository, never()).save(any());
    }

    @Test
    void getTransactionsByUserId_ShouldReturnMappedResponse() {
        // --- ARRANGE ---
        // On crée une entité complète (avec les dates !) pour éviter le NullPointerException
        PaymentTransaction tx = PaymentTransaction.builder()
                .transactionId(UUID.randomUUID())
                .userId(userId)
                .planId(planId)
                .amount(new BigDecimal("89.99"))
                .currency("usd")
                .status(PaymentStatus.SUCCEEDED)
                .createdAt(LocalDateTime.now()) // Important
                .updatedAt(LocalDateTime.now()) // Important
                .build();

        when(repository.findAllByUserId(userId)).thenReturn(List.of(tx));

        // --- ACT ---
        var results = paymentService.getTransactionsByUserId(userId);

        // --- ASSERT ---
        assertNotNull(results);
        assertEquals(1, results.size());
        assertEquals("SUCCEEDED", results.get(0).getStatus());
        assertEquals("89.99", results.get(0).getAmount().toString());
    }
}