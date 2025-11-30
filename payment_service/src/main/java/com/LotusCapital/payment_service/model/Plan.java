package com.LotusCapital.payment_service.model;

import lombok.*;

import java.math.BigDecimal;


@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Plan {
    private String planId;
    private String name;
    private BigDecimal amount;
    private String currency;
    private String description;
}
