package com.LotusCapital.payment_service.service;

import com.LotusCapital.payment_service.dto.NotificationEvent;
import com.LotusCapital.payment_service.dto.SubscriptionEvent;
import com.LotusCapital.payment_service.entities.PaymentTransaction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentEventPublisher {
    private final RabbitTemplate rabbitTemplate;

    public void publishPaymentSuccess(PaymentTransaction transaction) {
        log.info("[ORCHESTRATION] Publishing events for Transaction: {}", transaction.getTransactionId());

        // 1. Envoi vers Abonnement [cite: 83]
        SubscriptionEvent subEvent = SubscriptionEvent.builder()
                .userId(transaction.getUserId())
                .action("ACTIVATE_PLAN")
                .planId(transaction.getPlanId())
                .build();

        // Envoi asynchrone
        rabbitTemplate.convertAndSend("subscription_updates_queue", subEvent);

        // 2. Envoi vers Notification [cite: 89]
        NotificationEvent notifEvent = NotificationEvent.builder()
                .userId(transaction.getUserId())
                .type("PAYMENT_SUCCEEDED")
                .payload(Map.of(
                        "amount", transaction.getAmount().toString(),
                        "currency", transaction.getCurrency(),
                        "plan", transaction.getPlanId()
                ))
                .build();

        rabbitTemplate.convertAndSend("user_notifications_queue", notifEvent);

        log.info("[ORCHESTRATION] Events sent to RabbitMQ.");
    }
}
