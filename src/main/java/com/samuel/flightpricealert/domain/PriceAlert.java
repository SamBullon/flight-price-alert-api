package com.samuel.flightpricealert.domain;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Core domain entity representing a user's flight price alert.
 * When a route's price drops below the target threshold,
 * an alert event is published to Kafka for downstream notification services.
 */
@Entity
@Table(name = "price_alerts",
       indexes = {
           @Index(name = "idx_user_route", columnList = "user_id, origin, destination"),
           @Index(name = "idx_status", columnList = "status")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PriceAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(nullable = false, length = 3)
    private String origin;           // IATA code, e.g. "MTY"

    @Column(nullable = false, length = 3)
    private String destination;      // IATA code, e.g. "JFK"

    @Column(name = "target_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal targetPrice;

    @Column(name = "current_price", precision = 10, scale = 2)
    private BigDecimal currentPrice;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "triggered_at")
    private Instant triggeredAt;

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
        updatedAt = Instant.now();
        if (status == null) status = AlertStatus.ACTIVE;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public boolean isPriceTriggered(BigDecimal newPrice) {
        return newPrice.compareTo(this.targetPrice) <= 0;
    }

    public enum AlertStatus {
        ACTIVE, TRIGGERED, PAUSED, EXPIRED
    }
}
