package com.LotusCapital.payment_service.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@AllArgsConstructor
@NoArgsConstructor
public class CheckoutSessionResponse {

    @JsonProperty("url")
    private String url;

    @JsonProperty("transactionId")
    private String transactionId;

    @JsonProperty("stripe_session_id")
    private String stripeSessionId;
}
