package com.LotusCapital.payment_service.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;

/**
 * Utilitaire pour générer les signatures Stripe valides lors des tests Postman
 * Utilisez cet outil pour créer une signature correspondant au payload JSON
 */
public class StripeSignatureTestUtil {

    /**
     * Génère une signature Stripe valide pour un payload donné
     * @param payload - Le body JSON brut (exactement tel qu'il sera envoyé)
     * @param secret - Le webhook secret (sans le préfixe "whsec_")
     * @return La signature au format Stripe: t=TIMESTAMP,v1=SIGNATURE
     */
    public static String generateSignature(String payload, String secret)
            throws NoSuchAlgorithmException, InvalidKeyException {

        long timestamp = System.currentTimeMillis() / 1000;
        String signedContent = timestamp + "." + payload;

        // Extraire la partie secrète (après "whsec_")
        String secretBytes = secret.startsWith("whsec_")
                ? secret.substring(6)
                : secret;

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secretBytes.getBytes(), "HmacSHA256"));
        byte[] hmac = mac.doFinal(signedContent.getBytes());

        String signature = bytesToHex(hmac);
        return "t=" + timestamp + ",v1=" + signature;
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        // Exemple d'utilisation
        String secret = "whsec_test_a1XicQz6WnO0lKX3jhZAYeXzDH6hIgddmUrMbWPNt0vaIufL731InnJQo3";

        String payload = "{\"type\":\"checkout.session.completed\",\"data\":{\"object\":{\"id\":\"cs_test_a1XicQz6WnO0lKX3jhZAYeXzDH6hIgddmUrMbWPNt0vaIufL731InnJQo3\",\"object\":\"checkout.session\",\"payment_intent\":\"pi_test_a1XicQz6WnO0lKX3jhZAYeXzDH6hIgddmUrMbWPNt0vaIufL731InnJQo3\",\"payment_status\":\"paid\",\"amount_total\":8999,\"currency\":\"usd\"}}}";

        String signature = generateSignature(payload, secret);
        System.out.println("Signature pour Postman :");
        System.out.println(signature);
    }
}
