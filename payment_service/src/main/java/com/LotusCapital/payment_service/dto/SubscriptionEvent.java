package com.LotusCapital.payment_service.dto;


import lombok.Builder;
import lombok.Data;
import java.util.UUID;

@Data
@Builder
public class SubscriptionEvent {
    private UUID userId;
    private String action;
    private String planId;
}
