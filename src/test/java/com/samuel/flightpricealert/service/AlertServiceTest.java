package com.samuel.flightpricealert.service;

import com.samuel.flightpricealert.domain.PriceAlert;
import com.samuel.flightpricealert.domain.PriceAlert.AlertStatus;
import com.samuel.flightpricealert.dto.AlertDtos.*;
import com.samuel.flightpricealert.exception.AlertNotFoundException;
import com.samuel.flightpricealert.kafka.AlertEventProducer;
import com.samuel.flightpricealert.repository.FlightPriceRepository;
import com.samuel.flightpricealert.repository.PriceAlertRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AlertService")
class AlertServiceTest {

    @Mock PriceAlertRepository alertRepository;
    @Mock FlightPriceRepository flightPriceRepository;
    @Mock AlertEventProducer eventProducer;

    @InjectMocks AlertService alertService;

    private PriceAlert activeAlert;

    @BeforeEach
    void setUp() {
        activeAlert = PriceAlert.builder()
            .id("alert-001")
            .userId("user-123")
            .origin("MTY")
            .destination("JFK")
            .targetPrice(new BigDecimal("300.00"))
            .currency("USD")
            .status(AlertStatus.ACTIVE)
            .build();
    }

    @Nested
    @DisplayName("createAlert()")
    class CreateAlert {

        @Test
        @DisplayName("creates alert with ACTIVE status")
        void createsAlertSuccessfully() {
            CreateAlertRequest request = CreateAlertRequest.builder()
                .userId("user-123")
                .origin("MTY")
                .destination("JFK")
                .targetPrice(new BigDecimal("300.00"))
                .currency("USD")
                .build();

            when(flightPriceRepository.findByOriginAndDestinationAndCurrency(any(), any(), any()))
                .thenReturn(Optional.empty());
            when(alertRepository.save(any())).thenReturn(activeAlert);

            AlertResponse response = alertService.createAlert(request);

            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(AlertStatus.ACTIVE);

            ArgumentCaptor<PriceAlert> captor = ArgumentCaptor.forClass(PriceAlert.class);
            verify(alertRepository).save(captor.capture());
            assertThat(captor.getValue().getOrigin()).isEqualTo("MTY");
        }
    }

    @Nested
    @DisplayName("cancelAlert()")
    class CancelAlert {

        @Test
        @DisplayName("transitions ACTIVE alert to EXPIRED")
        void cancelsActiveAlert() {
            when(alertRepository.findByIdAndUserId("alert-001", "user-123"))
                .thenReturn(Optional.of(activeAlert));
            when(alertRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            AlertResponse response = alertService.cancelAlert("alert-001", "user-123");

            assertThat(response.getStatus()).isEqualTo(AlertStatus.EXPIRED);
        }

        @Test
        @DisplayName("throws when alert not found for user")
        void throwsWhenNotFound() {
            when(alertRepository.findByIdAndUserId(any(), any()))
                .thenReturn(Optional.empty());

            assertThatThrownBy(() -> alertService.cancelAlert("bad-id", "user-123"))
                .isInstanceOf(AlertNotFoundException.class);
        }

        @Test
        @DisplayName("throws when alert is already TRIGGERED")
        void throwsWhenAlreadyTriggered() {
            activeAlert.setStatus(AlertStatus.TRIGGERED);
            when(alertRepository.findByIdAndUserId(any(), any()))
                .thenReturn(Optional.of(activeAlert));

            assertThatThrownBy(() -> alertService.cancelAlert("alert-001", "user-123"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ACTIVE");
        }
    }

    @Nested
    @DisplayName("updatePriceAndEvaluate()")
    class PriceEvaluation {

        @Test
        @DisplayName("triggers alert and publishes event when price is at or below target")
        void triggersAlertWhenPriceMet() {
            PriceUpdateRequest req = new PriceUpdateRequest("MTY", "JFK", new BigDecimal("250.00"), "USD");

            when(flightPriceRepository.findByOriginAndDestinationAndCurrency("MTY", "JFK", "USD"))
                .thenReturn(Optional.empty());
            when(alertRepository.findActiveAlertsForRoute("MTY", "JFK"))
                .thenReturn(List.of(activeAlert));
            when(alertRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            alertService.updatePriceAndEvaluate(req);

            assertThat(activeAlert.getStatus()).isEqualTo(AlertStatus.TRIGGERED);
            assertThat(activeAlert.getTriggeredAt()).isNotNull();
            verify(eventProducer).publishAlertTriggered(any());
        }

        @Test
        @DisplayName("does NOT trigger alert when price is above target")
        void doesNotTriggerWhenPriceAboveTarget() {
            PriceUpdateRequest req = new PriceUpdateRequest("MTY", "JFK", new BigDecimal("450.00"), "USD");

            when(flightPriceRepository.findByOriginAndDestinationAndCurrency(any(), any(), any()))
                .thenReturn(Optional.empty());
            when(alertRepository.findActiveAlertsForRoute("MTY", "JFK"))
                .thenReturn(List.of(activeAlert));
            when(alertRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            alertService.updatePriceAndEvaluate(req);

            assertThat(activeAlert.getStatus()).isEqualTo(AlertStatus.ACTIVE);
            verify(eventProducer, never()).publishAlertTriggered(any());
        }
    }
}
