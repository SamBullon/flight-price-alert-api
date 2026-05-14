package com.samuel.flightpricealert.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.samuel.flightpricealert.domain.PriceAlert;
import com.samuel.flightpricealert.dto.AlertDtos.*;
import com.samuel.flightpricealert.service.AlertService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AlertController.class)
@DisplayName("AlertController")
class AlertControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @MockBean AlertService alertService;

    @Test
    @DisplayName("POST /api/v1/alerts - returns 201 with alert data")
    void createAlert_returns201() throws Exception {
        CreateAlertRequest request = CreateAlertRequest.builder()
            .userId("user-123")
            .origin("MTY")
            .destination("JFK")
            .targetPrice(new BigDecimal("300.00"))
            .currency("USD")
            .build();

        AlertResponse mockResponse = AlertResponse.builder()
            .id("alert-uuid-001")
            .userId("user-123")
            .origin("MTY")
            .destination("JFK")
            .targetPrice(new BigDecimal("300.00"))
            .currency("USD")
            .status(PriceAlert.AlertStatus.ACTIVE)
            .createdAt(Instant.now())
            .build();

        when(alertService.createAlert(any())).thenReturn(mockResponse);

        mockMvc.perform(post("/api/v1/alerts")
                .header("X-User-Id", "user-123")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value("alert-uuid-001"))
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andExpect(jsonPath("$.origin").value("MTY"))
            .andExpect(jsonPath("$.destination").value("JFK"));
    }

    @Test
    @DisplayName("POST /api/v1/alerts - returns 400 on invalid IATA code")
    void createAlert_returns400OnInvalidIata() throws Exception {
        CreateAlertRequest badRequest = CreateAlertRequest.builder()
            .userId("user-123")
            .origin("invalid")    // should be 3 uppercase letters
            .destination("JFK")
            .targetPrice(new BigDecimal("300.00"))
            .currency("USD")
            .build();

        mockMvc.perform(post("/api/v1/alerts")
                .header("X-User-Id", "user-123")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(badRequest)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/alerts - returns list of summaries")
    void listAlerts_returnsSummaries() throws Exception {
        AlertSummary summary = AlertSummary.builder()
            .id("alert-001")
            .origin("MTY")
            .destination("JFK")
            .targetPrice(new BigDecimal("300.00"))
            .status(PriceAlert.AlertStatus.ACTIVE)
            .build();

        when(alertService.getAlertsForUser("user-123")).thenReturn(List.of(summary));

        mockMvc.perform(get("/api/v1/alerts")
                .header("X-User-Id", "user-123"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value("alert-001"))
            .andExpect(jsonPath("$[0].origin").value("MTY"));
    }
}
