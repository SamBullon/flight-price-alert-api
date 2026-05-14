package com.samuel.flightpricealert.controller;

import com.samuel.flightpricealert.dto.AlertDtos.*;
import com.samuel.flightpricealert.service.AlertService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Primary REST API surface for flight price alerts.
 *
 * Design notes:
 * - User identity is passed via X-User-Id header (in prod: resolved from JWT).
 * - All mutations return the updated resource (HTTP 200 or 201).
 * - No controller-layer business logic — thin layer delegating to AlertService.
 */
@RestController
@RequestMapping("/api/v1/alerts")
@RequiredArgsConstructor
@Tag(name = "Price Alerts", description = "Manage flight price alerts")
public class AlertController {

    private final AlertService alertService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
        summary = "Create a price alert",
        description = "Creates a new alert. A Kafka event is published when the route price drops to or below the target."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Alert created"),
        @ApiResponse(responseCode = "400", description = "Invalid request body")
    })
    public ResponseEntity<AlertResponse> createAlert(
        @RequestHeader("X-User-Id") String userId,
        @Valid @RequestBody CreateAlertRequest request
    ) {
        request.setUserId(userId);
        AlertResponse response = alertService.createAlert(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{alertId}")
    @Operation(summary = "Get a specific alert by ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Alert found"),
        @ApiResponse(responseCode = "404", description = "Alert not found")
    })
    public ResponseEntity<AlertResponse> getAlert(
        @RequestHeader("X-User-Id") String userId,
        @Parameter(description = "Alert ID (UUID)") @PathVariable String alertId
    ) {
        return ResponseEntity.ok(alertService.getAlert(alertId, userId));
    }

    @GetMapping
    @Operation(summary = "List all alerts for the authenticated user")
    public ResponseEntity<List<AlertSummary>> getUserAlerts(
        @RequestHeader("X-User-Id") String userId
    ) {
        return ResponseEntity.ok(alertService.getAlertsForUser(userId));
    }

    @DeleteMapping("/{alertId}")
    @Operation(summary = "Cancel an active alert")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Alert cancelled"),
        @ApiResponse(responseCode = "404", description = "Alert not found"),
        @ApiResponse(responseCode = "409", description = "Alert is not in ACTIVE state")
    })
    public ResponseEntity<AlertResponse> cancelAlert(
        @RequestHeader("X-User-Id") String userId,
        @PathVariable String alertId
    ) {
        return ResponseEntity.ok(alertService.cancelAlert(alertId, userId));
    }
}
