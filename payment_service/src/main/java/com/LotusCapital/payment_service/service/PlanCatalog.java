package com.LotusCapital.payment_service.service;

import com.LotusCapital.payment_service.model.Plan;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Component
public class PlanCatalog {

    private final Map<String, Plan> plans = new HashMap<>();

    @PostConstruct
    public void init() {
        // Chargement des plans au démarrage de l'application

        // PRO MONTHLY
        plans.put("PRO_MONTHLY", Plan.builder()
                .planId("PRO_MONTHLY")
                .name("Pro Monthly")
                .amount(new BigDecimal("89.99"))
                .currency("usd")
                .description("Professional Tier - Monthly Billing")
                .build());

        // PREMIUM YEARLY
        plans.put("PREMIUM_YEARLY", Plan.builder()
                .planId("PREMIUM_YEARLY")
                .name("Premium Yearly")
                .amount(new BigDecimal("899.99"))
                .currency("usd")
                .description("VIP Tier - Yearly Billing")
                .build());

        // BASIC MONTHLY
        plans.put("BASIC_MONTHLY", Plan.builder()
                .planId("BASIC_MONTHLY")
                .name("Basic Monthly")
                .amount(new BigDecimal("29.99"))
                .currency("usd")
                .description("Starter Tier - Monthly Billing")
                .build());
    }

    public  Optional<Plan> getPlan(String planId) {
        return Optional.ofNullable(plans.get(planId));
    }
}
