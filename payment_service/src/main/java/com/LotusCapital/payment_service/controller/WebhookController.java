package com.LotusCapital.payment_service.controller;

import com.LotusCapital.payment_service.service.WebhookService;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
@Slf4j
public class WebhookController {

    private final WebhookService webhookService;

    @Value("${stripe.webhook.secret}")
    private String webhookSecret;

    @PostMapping("/stripe")
    public ResponseEntity<String> handleStripeWebhook(
            @RequestHeader(value = "Stripe-Signature") String sigHeader,
            @RequestBody String payload) {

        log.info("[STRIPE] Webhook received");

        // La partie securite pour la validation de la signature
        Event event;
        try{
            event = Webhook.constructEvent(
                    payload, sigHeader, webhookSecret
            );
        } catch (SignatureVerificationException e){
            log.warn("[SECURITY] Invalid Stripe Signature: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid Signature");
        } catch (StripeException e){
            log.warn("[STRIPE] Stripe exception: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Webhook Exception");
        }

        //passons a le traitement service pour le sauvegarder avec SUCCEDED
        try {
            webhookService.processEvent(event);
            return ResponseEntity.ok("Webhook Processed");

        }
        catch (Exception e){
            log.error("[WEBHOOK] Error processing event: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Webhook Processing Error");
        }
    }
}
