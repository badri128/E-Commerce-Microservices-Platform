package com.badri.notification.service;

import com.badri.order.event.OrderPlacedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final JavaMailSender mailSender;
    private final RedisTemplate<String, String> redisTemplate;

    private static final String PROCESSED_KEY_PREFIX = "notification:processed:";
    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);

    public void sendOrderConfirmation(OrderPlacedEvent event) {
        String subject = "Order Confirmed — #" + event.getOrderId();
        String body = buildEmailBody(event);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(event.getUserEmail());
        message.setSubject(subject);
        message.setText(body);

        mailSender.send(message);
        log.info("Order confirmation email sent to: {}", event.getUserEmail());
    }

    public boolean isAlreadyProcessed(String eventId) {
        return Boolean.TRUE.equals(
                redisTemplate.hasKey(PROCESSED_KEY_PREFIX + eventId)
        );
    }

    public void markProcessed(String eventId) {
        redisTemplate.opsForValue().set(
                PROCESSED_KEY_PREFIX + eventId,
                "processed",
                IDEMPOTENCY_TTL
        );
    }

    private String buildEmailBody(OrderPlacedEvent event) {
        StringBuilder sb = new StringBuilder();
        sb.append("Thank you for your order!\n\n");
        sb.append("Order ID: ").append(event.getOrderId()).append("\n");
        sb.append("Total: ₹").append(event.getTotalAmount()).append("\n\n");
        sb.append("Items:\n");
        event.getItems().forEach(item ->
                sb.append("  - ").append(item.getProductName())
                  .append(" x").append(item.getQuantity())
                  .append(" @ ₹").append(item.getUnitPrice()).append("\n")
        );
        return sb.toString();
    }
}
