package com.LotusCapital.payment_service.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PaymentInitiationRequest {

    @NotBlank(message = "Plan ID must not be blank")
    private String planId;
}
