package com.LotusCapital.payment_service.service;

import com.LotusCapital.payment_service.dto.PaymentTransactionResponse;
import com.LotusCapital.payment_service.entities.PaymentStatus;
import com.LotusCapital.payment_service.entities.PaymentTransaction;
import com.LotusCapital.payment_service.repository.PaymentTransactionRepository;
import com.stripe.model.Event;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WebhookService {
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final PaymentEventPublisher eventPublisher;
    @Transactional
    public void processEvent(Event event) {

        log.info("[WEBHOOK] Processing event type: {}", event.getType());

        //more security
        if ("checkout.session.completed".equals(event.getType())) {
            Optional<StripeObject> object = event.getDataObjectDeserializer().getObject();

            if (object.isPresent() && object.get() instanceof Session session) {
                handleCheckoutSessionCompleted(session);
            } else {
                log.error("[WEBHOOK] Deserialization failed for event: {}", event.getId());
            }
        }

    }

    private void handleCheckoutSessionCompleted(Session session) {
         String clientReferenceId = session.getClientReferenceId();
         String paymentIntentId = session.getPaymentIntent();

            log.info("[WEBHOOK] Checkout session completed for clientReferenceId: {}, paymentIntentId: {}",
                    clientReferenceId, paymentIntentId);

            // stop this part
//        PaymentTransaction transaction = paymentTransactionRepository.findByStripeSessionId(session.getId())
//                .orElseThrow(() -> new IllegalStateException("Transaction not found for session ID: " + session.getId()));

        UUID transactionId = UUID.fromString(clientReferenceId);
        PaymentTransaction transaction = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new RuntimeException("Transaction introuvable avec ID: " + transactionId));
        if (transaction.getStatus() == PaymentStatus.SUCCEEDED)
            log.info("[WEBHOOK] Transaction {} already processed.", transaction.getTransactionId());

        transaction.setStatus(PaymentStatus.SUCCEEDED);
        paymentTransactionRepository.save(transaction);
        log.info("[WEBHOOK] transaction {} updated to SUCCEEDED.", transaction.getTransactionId());

        try {
            eventPublisher.publishPaymentSuccess(transaction);
        } catch (Exception e) {
            // On log l'erreur mais on ne rollback pas la DB car l'argent est encaissé
            log.error("[CRITICAL] Failed to publish RabbitMQ events for tx: {}", transaction.getTransactionId(), e);
        }
    }
}
