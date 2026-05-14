package com.samuel.flightpricealert.kafka;

import com.samuel.flightpricealert.dto.AlertTriggeredEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Publishes alert-triggered events to Kafka.
 *
 * Topic: alert.triggered
 * Key:   alertId (ensures ordering per alert)
 *
 * Downstream consumers handle:
 *   - Push notifications (mobile)
 *   - Email delivery
 *   - In-app notification store
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AlertEventProducer {

    private final KafkaTemplate<String, AlertTriggeredEvent> kafkaTemplate;

    @Value("${kafka.topics.alert-triggered:alert.triggered}")
    private String topic;

    public void publishAlertTriggered(AlertTriggeredEvent event) {
        log.info("Publishing alert triggered event | alertId={} route={}->{} price={}",
            event.getAlertId(), event.getOrigin(), event.getDestination(), event.getActualPrice());

        CompletableFuture<SendResult<String, AlertTriggeredEvent>> future =
            kafkaTemplate.send(topic, event.getAlertId(), event);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish alert event | alertId={} error={}",
                    event.getAlertId(), ex.getMessage(), ex);
            } else {
                log.debug("Alert event published | alertId={} partition={} offset={}",
                    event.getAlertId(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
            }
        });
    }
}
