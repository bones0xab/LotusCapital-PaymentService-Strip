package com.LotusCapital.payment_service.dto;

import lombok.Builder;
import lombok.Data;
import java.util.UUID;
import java.util.Map;

@Data
@Builder
public class NotificationEvent {
    private UUID userId;
    private String type;
    private Map<String, String> payload;
}