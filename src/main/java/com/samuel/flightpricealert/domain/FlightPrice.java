package com.samuel.flightpricealert.domain;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Represents the latest observed market price for a given route.
 * Populated by the price ingestion service (simulated here via scheduler).
 * Real-world integration point: Amadeus API, Skyscanner, or internal pricing engine.
 */
@Entity
@Table(name = "flight_prices",
       uniqueConstraints = @UniqueConstraint(
           name = "uq_route", columnNames = {"origin", "destination", "currency"}
       ))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FlightPrice {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false, length = 3)
    private String origin;

    @Column(nullable = false, length = 3)
    private String destination;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    @Column(name = "source")
    private String source;  // e.g. "amadeus", "internal", "mock"

    @PrePersist
    @PreUpdate
    protected void onSave() {
        observedAt = Instant.now();
    }
}
