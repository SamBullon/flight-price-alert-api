package com.samuel.flightpricealert.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Event published to Kafka topic "alert.triggered" when a route's price
 * drops at or below the user's target.
 *
 * Downstream consumers (notification service, email service, push service)
 * subscribe to this topic to complete the alert delivery pipeline.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlertTriggeredEvent {

    private String alertId;
    private String userId;
    private String origin;
    private String destination;
    private BigDecimal targetPrice;
    private BigDecimal actualPrice;
    private String currency;
    private BigDecimal savingsAmount;    // targetPrice - actualPrice
    private double savingsPercent;       // how much cheaper than target
    private Instant triggeredAt;
    private String eventSource;          // "price-check-scheduler" | "manual-update"
}
