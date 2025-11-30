package com.LotusCapital.payment_service.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PaymentTransactionResponse {
    private String transactionId;   // String est plus simple pour le JSON front
    private String status;          // PENDING, SUCCEEDED...
    private String planId;
    private BigDecimal amount;
    private String currency;
    private LocalDateTime date;     // Spring Boot le sérialisera en ISO-8601
    private String stripeSessionId;

}
