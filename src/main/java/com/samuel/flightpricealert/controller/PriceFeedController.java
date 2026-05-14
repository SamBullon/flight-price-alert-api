package com.samuel.flightpricealert.controller;

import com.samuel.flightpricealert.dto.AlertDtos.PriceUpdateRequest;
import com.samuel.flightpricealert.service.AlertService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Internal endpoint for updating flight prices.
 *
 * In production, this would be replaced (or augmented) by a Kafka consumer
 * that ingests from a pricing feed topic. Exposed here to allow:
 *  - Manual testing via Swagger UI
 *  - Integration with any HTTP-based price feed
 *  - Demo/recruiter review without requiring a full Kafka price-feed setup
 */
@RestController
@RequestMapping("/api/v1/prices")
@RequiredArgsConstructor
@Tag(name = "Price Feed", description = "Internal price update endpoint (simulates pricing feed)")
public class PriceFeedController {

    private final AlertService alertService;

    @PostMapping("/update")
    @Operation(
        summary = "Push a price update",
        description = "Updates the market price for a route and triggers evaluation of all active alerts. " +
                      "This simulates what a real pricing feed consumer would do via Kafka."
    )
    public ResponseEntity<Map<String, String>> updatePrice(
        @Valid @RequestBody PriceUpdateRequest request
    ) {
        alertService.updatePriceAndEvaluate(request);
        return ResponseEntity.ok(Map.of(
            "status", "accepted",
            "message", "Price update processed. Active alerts evaluated."
        ));
    }
}
