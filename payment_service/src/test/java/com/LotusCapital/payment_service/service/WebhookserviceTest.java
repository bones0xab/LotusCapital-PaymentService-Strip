package com.LotusCapital.payment_service.service;

import com.LotusCapital.payment_service.entities.PaymentStatus;
import com.LotusCapital.payment_service.entities.PaymentTransaction;
import com.LotusCapital.payment_service.repository.PaymentTransactionRepository;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.checkout.Session;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebhookServiceTest {

    @Mock
    private PaymentTransactionRepository repository;

    @Mock
    private PaymentEventPublisher eventPublisher;

    @InjectMocks
    private WebhookService webhookService;

    // --- TEST 1 : Cas Nominal (Tout se passe bien) ---
    @Test
    void processEvent_ShouldUpdateStatusAndPublish_WhenSuccess() {
        // 1. ARRANGE (Préparation des Mocks)
        UUID transactionId = UUID.randomUUID();

        // Mock de la chaîne d'objets Stripe (Event -> Deserializer -> Session)
        // On évite de construire du JSON complexe, on mock les getters directement.
        Event mockEvent = mock(Event.class);
        EventDataObjectDeserializer mockDeserializer = mock(EventDataObjectDeserializer.class);
        Session mockSession = mock(Session.class);

        when(mockEvent.getType()).thenReturn("checkout.session.completed");
        when(mockEvent.getDataObjectDeserializer()).thenReturn(mockDeserializer);
        when(mockDeserializer.getObject()).thenReturn(Optional.of(mockSession));

        // Données de la session Stripe simulée
        when(mockSession.getClientReferenceId()).thenReturn(transactionId.toString());
        when(mockSession.getPaymentIntent()).thenReturn("pi_fake_123");

        // Transaction existante en base (PENDING)
        PaymentTransaction existingTx = PaymentTransaction.builder()
                .transactionId(transactionId)
                .status(PaymentStatus.PENDING)
                .build();

        // Simulation : Quand on cherche cet ID, on trouve la transaction
        when(repository.findById(transactionId)).thenReturn(Optional.of(existingTx));

        // 2. ACT (Action)
        webhookService.processEvent(mockEvent);

        // 3. ASSERT (Vérification)
        // Vérifie que le statut est passé à SUCCEEDED
        assertEquals(PaymentStatus.SUCCEEDED, existingTx.getStatus());

        // Vérifie qu'on a bien sauvegardé en base
        verify(repository).save(existingTx);

        // Vérifie qu'on a bien déclenché l'orchestration RabbitMQ
        verify(eventPublisher).publishPaymentSuccess(existingTx);
    }

    // --- TEST 2 : Cas "Transaction Introuvable" ---
    @Test
    void processEvent_ShouldThrowException_WhenTransactionNotFound() {
        // ARRANGE
        UUID unknownId = UUID.randomUUID();

        // Mock Stripe standard
        Event mockEvent = mock(Event.class);
        EventDataObjectDeserializer mockDeserializer = mock(EventDataObjectDeserializer.class);
        Session mockSession = mock(Session.class);

        when(mockEvent.getType()).thenReturn("checkout.session.completed");
        when(mockEvent.getDataObjectDeserializer()).thenReturn(mockDeserializer);
        when(mockDeserializer.getObject()).thenReturn(Optional.of(mockSession));

        when(mockSession.getClientReferenceId()).thenReturn(unknownId.toString());

        // Le repository ne trouve rien (Optional.empty)
        when(repository.findById(unknownId)).thenReturn(Optional.empty());

        // ACT & ASSERT
        // On s'attend à une RuntimeException car ton service fait .orElseThrow()
        assertThrows(RuntimeException.class, () -> webhookService.processEvent(mockEvent));

        // On vérifie qu'on n'a RIEN sauvegardé ni publié
        verify(repository, never()).save(any());
        verify(eventPublisher, never()).publishPaymentSuccess(any());
    }

    // --- TEST 3 : Cas "RabbitMQ Plante" (Résilience) ---
    @Test
    void processEvent_ShouldSaveToDB_EvenIfPublisherFails() {
        // ARRANGE
        UUID transactionId = UUID.randomUUID();

        // ... (Même setup Stripe que Test 1) ...
        Event mockEvent = mock(Event.class);
        EventDataObjectDeserializer mockDeserializer = mock(EventDataObjectDeserializer.class);
        Session mockSession = mock(Session.class);
        when(mockEvent.getType()).thenReturn("checkout.session.completed");
        when(mockEvent.getDataObjectDeserializer()).thenReturn(mockDeserializer);
        when(mockDeserializer.getObject()).thenReturn(Optional.of(mockSession));
        when(mockSession.getClientReferenceId()).thenReturn(transactionId.toString());

        PaymentTransaction existingTx = PaymentTransaction.builder()
                .transactionId(transactionId)
                .status(PaymentStatus.PENDING)
                .build();

        when(repository.findById(transactionId)).thenReturn(Optional.of(existingTx));

        // 🔥 Simulation : Le Publisher lance une exception (ex: RabbitMQ down)
        // doThrow est utilisé pour les méthodes void
        doThrow(new RuntimeException("RabbitMQ Down")).when(eventPublisher).publishPaymentSuccess(any());

        // ACT
        // Cela ne doit PAS lancer d'exception car ton service a un try-catch autour du publisher
        webhookService.processEvent(mockEvent);

        // ASSERT
        // La transaction doit quand même être SUCCEEDED en base (L'argent est là !)
        assertEquals(PaymentStatus.SUCCEEDED, existingTx.getStatus());

        // On vérifie que le save a bien eu lieu malgré l'erreur RabbitMQ
        verify(repository).save(existingTx);
    }
}