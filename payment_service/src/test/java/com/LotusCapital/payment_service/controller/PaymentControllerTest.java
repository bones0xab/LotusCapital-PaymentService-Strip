package com.LotusCapital.payment_service.controller;

import com.LotusCapital.payment_service.dto.CheckoutSessionResponse;
import com.LotusCapital.payment_service.dto.PaymentInitiationRequest;
import com.LotusCapital.payment_service.dto.PaymentTransactionResponse;
import com.LotusCapital.payment_service.service.PaymentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
// 👇 IMPORT UNIQUE ET CORRECT (Spring Boot 3.4+)
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentController.class)
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    // 👇 1. MOCK DU SERVICE MÉTIER
    @MockitoBean
    private PaymentService paymentService;

    // 👇 2. MOCK DU CONTEXTE JPA (Correction de l'erreur "metamodel must not be empty")
    // Il doit être ici, en tant que champ, pas sur la classe !
    @MockitoBean
    private JpaMetamodelMappingContext jpaMappingContext;

    private UUID userId;
    private String planId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        planId = "PRO_MONTHLY";
    }

    // --- TEST 1 : Health Check ---
    @Test
    void health_ShouldReturn200() throws Exception {
        mockMvc.perform(get("/internal/payments/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.version").exists());
    }

    // --- TEST 2 : Création de Session (Succès) ---
    @Test
    void createCheckoutSession_ShouldReturn200_WhenValid() throws Exception {
        PaymentInitiationRequest request = new PaymentInitiationRequest();
        request.setPlanId(planId);

        CheckoutSessionResponse mockResponse = new CheckoutSessionResponse(
                "https://checkout.stripe.com/pay/cs_test_123",
                UUID.randomUUID().toString(),
                "cs_test_123"
        );

        when(paymentService.createCheckoutSession(any(UUID.class), eq(planId)))
                .thenReturn(mockResponse);

        mockMvc.perform(post("/internal/payments/create-checkout-session")
                        .header("X-User-ID", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://checkout.stripe.com/pay/cs_test_123"))
                .andExpect(jsonPath("$.stripe_session_id").value("cs_test_123"));
    }

    // --- TEST 3 : Création de Session (Erreur Métier) ---
    @Test
    void createCheckoutSession_ShouldReturn400_WhenPlanInvalid() throws Exception {
        when(paymentService.createCheckoutSession(any(UUID.class), eq("BAD_PLAN")))
                .thenThrow(new IllegalArgumentException("Plan invalide"));

        PaymentInitiationRequest request = new PaymentInitiationRequest();
        request.setPlanId("BAD_PLAN");

        mockMvc.perform(post("/internal/payments/create-checkout-session")
                        .header("X-User-ID", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Plan invalide"));
    }

    // --- TEST 4 : Création de Session (Erreur Technique) ---
    @Test
    void createCheckoutSession_ShouldReturn500_WhenUnexpectedError() throws Exception {
        when(paymentService.createCheckoutSession(any(), any()))
                .thenThrow(new RuntimeException("Erreur Stripe inattendue"));

        PaymentInitiationRequest request = new PaymentInitiationRequest();
        request.setPlanId(planId);

        mockMvc.perform(post("/internal/payments/create-checkout-session")
                        .header("X-User-ID", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("Failed to create checkout session: Erreur Stripe inattendue"));
    }

    // --- TEST 5 : Historique (Succès) ---
    @Test
    void getTransactions_ShouldReturnList_WhenFound() throws Exception {
        PaymentTransactionResponse tx = new PaymentTransactionResponse(
                UUID.randomUUID().toString(),
                "SUCCEEDED",
                planId,
                new BigDecimal("89.99"),
                "USD",
                null,
                "cs_test_123"
        );

        when(paymentService.getTransactionsByUserId(userId))
                .thenReturn(List.of(tx));

        mockMvc.perform(get("/internal/payments/users/{userId}/transactions", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("SUCCEEDED"))
                .andExpect(jsonPath("$[0].amount").value(89.99));
    }

    // --- TEST 6 : Historique (Vide) ---
    @Test
    void getTransactions_ShouldReturn404_WhenEmpty() throws Exception {
        when(paymentService.getTransactionsByUserId(userId))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/internal/payments/users/{userId}/transactions", userId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());
    }
}