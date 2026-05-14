package com.samuel.flightpricealert.dto;

import com.samuel.flightpricealert.domain.PriceAlert;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

public class AlertDtos {

    /**
     * Request body for creating a new price alert.
     * Origin/destination use IATA 3-letter airport codes.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateAlertRequest {

        @NotBlank(message = "userId is required")
        private String userId;

        @NotBlank(message = "origin is required")
        @Size(min = 3, max = 3, message = "origin must be a 3-letter IATA code")
        @Pattern(regexp = "[A-Z]{3}", message = "origin must be uppercase letters only")
        private String origin;

        @NotBlank(message = "destination is required")
        @Size(min = 3, max = 3, message = "destination must be a 3-letter IATA code")
        @Pattern(regexp = "[A-Z]{3}", message = "destination must be uppercase letters only")
        private String destination;

        @NotNull(message = "targetPrice is required")
        @DecimalMin(value = "0.01", message = "targetPrice must be greater than zero")
        private BigDecimal targetPrice;

        @NotBlank(message = "currency is required")
        @Size(min = 3, max = 3, message = "currency must be a 3-letter ISO code")
        private String currency;
    }

    /**
     * Full alert response returned to API consumers.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AlertResponse {
        private String id;
        private String userId;
        private String origin;
        private String destination;
        private BigDecimal targetPrice;
        private BigDecimal currentPrice;
        private String currency;
        private PriceAlert.AlertStatus status;
        private Instant createdAt;
        private Instant updatedAt;
        private Instant triggeredAt;
    }

    /**
     * Lightweight summary used in list endpoints.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AlertSummary {
        private String id;
        private String origin;
        private String destination;
        private BigDecimal targetPrice;
        private BigDecimal currentPrice;
        private PriceAlert.AlertStatus status;
    }

    /**
     * Request to manually update current price (for testing/admin use).
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PriceUpdateRequest {

        @NotBlank
        @Size(min = 3, max = 3)
        @Pattern(regexp = "[A-Z]{3}")
        private String origin;

        @NotBlank
        @Size(min = 3, max = 3)
        @Pattern(regexp = "[A-Z]{3}")
        private String destination;

        @NotNull
        @DecimalMin("0.01")
        private BigDecimal newPrice;

        @NotBlank
        @Size(min = 3, max = 3)
        private String currency;
    }
}
