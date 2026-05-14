package com.samuel.flightpricealert.service;

import com.samuel.flightpricealert.domain.FlightPrice;
import com.samuel.flightpricealert.domain.PriceAlert;
import com.samuel.flightpricealert.domain.PriceAlert.AlertStatus;
import com.samuel.flightpricealert.dto.AlertDtos.*;
import com.samuel.flightpricealert.dto.AlertTriggeredEvent;
import com.samuel.flightpricealert.exception.AlertNotFoundException;
import com.samuel.flightpricealert.kafka.AlertEventProducer;
import com.samuel.flightpricealert.repository.FlightPriceRepository;
import com.samuel.flightpricealert.repository.PriceAlertRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

/**
 * Core business logic for flight price alert lifecycle.
 *
 * Design decisions:
 * - Alerts are evaluated lazily (on price update) AND eagerly (on schedule).
 * - State transitions: ACTIVE → TRIGGERED (terminal per alert cycle).
 * - Events are published AFTER the DB state is committed to avoid ghost events.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AlertService {

    private final PriceAlertRepository alertRepository;
    private final FlightPriceRepository flightPriceRepository;
    private final AlertEventProducer eventProducer;

    // ─── Create ─────────────────────────────────────────────────────────────

    @Transactional
    public AlertResponse createAlert(CreateAlertRequest request) {
        log.info("Creating alert | userId={} route={}->{} target={}",
            request.getUserId(), request.getOrigin(),
            request.getDestination(), request.getTargetPrice());

        PriceAlert alert = PriceAlert.builder()
            .userId(request.getUserId())
            .origin(request.getOrigin().toUpperCase())
            .destination(request.getDestination().toUpperCase())
            .targetPrice(request.getTargetPrice())
            .currency(request.getCurrency().toUpperCase())
            .status(AlertStatus.ACTIVE)
            .build();

        // Eagerly populate current price if we already have market data for this route
        flightPriceRepository
            .findByOriginAndDestinationAndCurrency(
                alert.getOrigin(), alert.getDestination(), alert.getCurrency())
            .ifPresent(fp -> alert.setCurrentPrice(fp.getPrice()));

        PriceAlert saved = alertRepository.save(alert);
        return toResponse(saved);
    }

    // ─── Read ────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public AlertResponse getAlert(String alertId, String userId) {
        return toResponse(findAlertForUser(alertId, userId));
    }

    @Transactional(readOnly = true)
    public List<AlertSummary> getAlertsForUser(String userId) {
        return alertRepository.findByUserId(userId).stream()
            .map(this::toSummary)
            .toList();
    }

    // ─── Cancel ──────────────────────────────────────────────────────────────

    @Transactional
    public AlertResponse cancelAlert(String alertId, String userId) {
        PriceAlert alert = findAlertForUser(alertId, userId);

        if (alert.getStatus() != AlertStatus.ACTIVE) {
            throw new IllegalStateException(
                "Only ACTIVE alerts can be cancelled. Current status: " + alert.getStatus());
        }

        alert.setStatus(AlertStatus.EXPIRED);
        return toResponse(alertRepository.save(alert));
    }

    // ─── Price Update (manual / admin / external feed) ───────────────────────

    @Transactional
    public void updatePriceAndEvaluate(PriceUpdateRequest request) {
        log.info("Price update received | route={}->{} price={} currency={}",
            request.getOrigin(), request.getDestination(),
            request.getNewPrice(), request.getCurrency());

        // Upsert market price
        FlightPrice flightPrice = flightPriceRepository
            .findByOriginAndDestinationAndCurrency(
                request.getOrigin(), request.getDestination(), request.getCurrency())
            .orElse(FlightPrice.builder()
                .origin(request.getOrigin())
                .destination(request.getDestination())
                .currency(request.getCurrency())
                .source("api-update")
                .build());

        flightPrice.setPrice(request.getNewPrice());
        flightPriceRepository.save(flightPrice);

        // Evaluate all active alerts for this route
        evaluateAlertsForRoute(request.getOrigin(), request.getDestination(),
            request.getNewPrice(), request.getCurrency(), "manual-update");
    }

    // ─── Scheduled Price Check ────────────────────────────────────────────────

    /**
     * Periodic re-evaluation of all active alerts against latest known prices.
     * In production this would fan out to a pricing service or external API.
     * Here we check our local FlightPrice table (populated by the price feed).
     */
    @Scheduled(fixedRateString = "${alert.check.interval-ms:60000}")
    public void scheduledPriceCheck() {
        log.debug("Running scheduled price check...");

        List<PriceAlert> activeAlerts = alertRepository.findByStatus(AlertStatus.ACTIVE);
        if (activeAlerts.isEmpty()) return;

        // Group by route to avoid redundant price lookups
        activeAlerts.stream()
            .collect(java.util.stream.Collectors.groupingBy(
                a -> a.getOrigin() + ":" + a.getDestination() + ":" + a.getCurrency()))
            .forEach((routeKey, alerts) -> {
                PriceAlert first = alerts.get(0);
                flightPriceRepository
                    .findByOriginAndDestinationAndCurrency(
                        first.getOrigin(), first.getDestination(), first.getCurrency())
                    .ifPresent(fp ->
                        evaluateAlertsForRoute(
                            first.getOrigin(), first.getDestination(),
                            fp.getPrice(), first.getCurrency(), "price-check-scheduler")
                    );
            });
    }

    // ─── Private helpers ─────────────────────────────────────────────────────

    private void evaluateAlertsForRoute(
        String origin, String destination,
        BigDecimal newPrice, String currency, String eventSource) {

        List<PriceAlert> activeAlerts =
            alertRepository.findActiveAlertsForRoute(origin, destination);

        for (PriceAlert alert : activeAlerts) {
            alert.setCurrentPrice(newPrice);

            if (alert.isPriceTriggered(newPrice)) {
                log.info("Alert triggered! | alertId={} userId={} target={} actual={}",
                    alert.getId(), alert.getUserId(), alert.getTargetPrice(), newPrice);

                alert.setStatus(AlertStatus.TRIGGERED);
                alert.setTriggeredAt(Instant.now());
                alertRepository.save(alert);

                publishTriggeredEvent(alert, newPrice, eventSource);
            } else {
                alertRepository.save(alert);  // persist updated currentPrice
            }
        }
    }

    private void publishTriggeredEvent(PriceAlert alert, BigDecimal actualPrice, String source) {
        BigDecimal savings = alert.getTargetPrice().subtract(actualPrice).abs();
        double savingsPct = savings
            .divide(alert.getTargetPrice(), 4, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(100))
            .doubleValue();

        AlertTriggeredEvent event = AlertTriggeredEvent.builder()
            .alertId(alert.getId())
            .userId(alert.getUserId())
            .origin(alert.getOrigin())
            .destination(alert.getDestination())
            .targetPrice(alert.getTargetPrice())
            .actualPrice(actualPrice)
            .currency(alert.getCurrency())
            .savingsAmount(savings)
            .savingsPercent(savingsPct)
            .triggeredAt(Instant.now())
            .eventSource(source)
            .build();

        eventProducer.publishAlertTriggered(event);
    }

    private PriceAlert findAlertForUser(String alertId, String userId) {
        return alertRepository.findByIdAndUserId(alertId, userId)
            .orElseThrow(() -> new AlertNotFoundException(alertId));
    }

    private AlertResponse toResponse(PriceAlert a) {
        return AlertResponse.builder()
            .id(a.getId())
            .userId(a.getUserId())
            .origin(a.getOrigin())
            .destination(a.getDestination())
            .targetPrice(a.getTargetPrice())
            .currentPrice(a.getCurrentPrice())
            .currency(a.getCurrency())
            .status(a.getStatus())
            .createdAt(a.getCreatedAt())
            .updatedAt(a.getUpdatedAt())
            .triggeredAt(a.getTriggeredAt())
            .build();
    }

    private AlertSummary toSummary(PriceAlert a) {
        return AlertSummary.builder()
            .id(a.getId())
            .origin(a.getOrigin())
            .destination(a.getDestination())
            .targetPrice(a.getTargetPrice())
            .currentPrice(a.getCurrentPrice())
            .status(a.getStatus())
            .build();
    }
}
