package com.LotusCapital.payment_service.controller;

import com.LotusCapital.payment_service.service.WebhookService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.net.Webhook;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.mock.http.server.reactive.MockServerHttpRequest.post;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 👇 Important : On injecte une fausse clé secrète pour que le Controller puisse démarrer
@TestPropertySource(properties = "stripe.webhook.secret=whsec_test_secret")
@WebMvcTest(WebhookController.class)
class WebhookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WebhookService webhookService;

    // Pour éviter l'erreur JPA si ta config n'est pas parfaitement isolée
    @MockitoBean
    private org.springframework.data.jpa.mapping.JpaMetamodelMappingContext jpaMappingContext;

    // Données de test
    private final String payload = "{\"id\": \"evt_123\"}";
    private final String sigHeader = "t=123,v1=signature";

    // --- TEST 1 : CAS NOMINAL (Succès) ---
    @Test
    void handleStripeWebhook_ShouldReturn200_WhenSignatureIsValid() throws Exception {
        // ARRANGE
        Event mockEvent = new Event(); // Un événement vide suffit

        // ⚡ LA MAGIE DU STATIC MOCK ⚡
        // On ouvre un contexte où la classe Webhook est "piratée"
        try (MockedStatic<Webhook> webhookMock = Mockito.mockStatic(Webhook.class)) {

            // On dit : "Si constructEvent est appelé avec n'importe quoi, retourne mon mockEvent"
            webhookMock.when(() -> Webhook.constructEvent(any(), any(), any()))
                    .thenReturn(mockEvent);

            // ACT & ASSERT
            mockMvc.perform(post(URI.create("/api/v1/webhooks/stripe"))
                            .header("Stripe-Signature", sigHeader)
                            .content(payload)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(content().string("Webhook Processed"));

            // VERIFY : On vérifie que le service a bien reçu l'ordre
            verify(webhookService).processEvent(mockEvent);
        }
    }

    // --- TEST 2 : CAS D'ATTAQUE (Signature Invalide) ---
    @Test
    void handleStripeWebhook_ShouldReturn400_WhenSignatureIsInvalid() throws Exception {
        try (MockedStatic<Webhook> webhookMock = Mockito.mockStatic(Webhook.class)) {

            // On force Stripe à dire "Signature Invalide"
            webhookMock.when(() -> Webhook.constructEvent(any(), any(), any()))
                    .thenThrow(new SignatureVerificationException("Invalid Signature", "sig_header"));

            // ACT & ASSERT
            mockMvc.perform(post(URI.create("/api/v1/webhooks/stripe"))
                            .header("Stripe-Signature", "bad_signature")
                            .content(payload)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest()) // 400
                    .andExpect(content().string("Invalid Signature"));

            // VERIFY : Le service NE DOIT PAS être appelé (Sécurité)
            verify(webhookService, never()).processEvent(any());
        }
    }

    // --- TEST 3 : CAS CRASH SERVICE (Erreur 500) ---
    @Test
    void handleStripeWebhook_ShouldReturn500_WhenServiceFails() throws Exception {
        Event mockEvent = new Event();

        try (MockedStatic<Webhook> webhookMock = Mockito.mockStatic(Webhook.class)) {
            // 1. La signature passe...
            webhookMock.when(() -> Webhook.constructEvent(any(), any(), any()))
                    .thenReturn(mockEvent);

            // 2. ...MAIS le service plante (ex: Base de données down)
            doThrow(new RuntimeException("DB Down")).when(webhookService).processEvent(any());

            // ACT & ASSERT
            mockMvc.perform(post(URI.create("/api/v1/webhooks/stripe"))
                            .header("Stripe-Signature", sigHeader)
                            .content(payload)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isInternalServerError()) // 500
                    .andExpect(content().string("Webhook Processing Error"));
        }
    }

    // Imports statiques nécessaires pour que le code soit propre
    // (A ajouter manuellement si ton IDE ne le fait pas)
    /*
    import static org.mockito.ArgumentMatchers.any;
    import static org.mockito.Mockito.*;
    import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
    import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
    import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
    */
}