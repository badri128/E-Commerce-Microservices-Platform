package com.badri.notification.consumer;

import com.badri.notification.service.NotificationService;
import com.badri.order.event.OrderPlacedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Kafka consumer for order events.
 *
 * Interview point: We use a consumer group so multiple instances of
 * notification-service share the load — each partition is consumed
 * by exactly one instance in the group.
 *
 * Idempotency: We check eventId before processing to handle
 * duplicate messages (at-least-once delivery guarantee from Kafka).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventConsumer {

    private final NotificationService notificationService;

    @KafkaListener(
            topics = "order.placed",
            groupId = "notification-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void handleOrderPlaced(
            @Payload OrderPlacedEvent event,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        log.info("Received OrderPlacedEvent: orderId={}, partition={}, offset={}",
                event.getOrderId(), partition, offset);

        try {
            // Idempotency check — skip if already processed
            if (notificationService.isAlreadyProcessed(event.getEventId())) {
                log.warn("Duplicate event skipped: {}", event.getEventId());
                return;
            }

            notificationService.sendOrderConfirmation(event);
            notificationService.markProcessed(event.getEventId());

            log.info("Order confirmation sent for orderId: {}", event.getOrderId());
        } catch (Exception e) {
            log.error("Failed to process OrderPlacedEvent {}: {}", event.getOrderId(), e.getMessage());
            // Re-throw to trigger Kafka retry / DLQ
            throw new RuntimeException("Notification processing failed", e);
        }
    }
}
