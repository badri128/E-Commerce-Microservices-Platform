package com.badri.order.service;

import com.badri.order.dto.OrderDto.*;
import com.badri.order.entity.Order;
import com.badri.order.entity.OrderItem;
import com.badri.order.entity.OrderStatus;
import com.badri.order.event.OrderPlacedEvent;
import com.badri.order.repository.OrderRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final String ORDERS_CACHE = "orders";
    private static final String ORDER_PLACED_TOPIC = "order.placed";

    private final OrderRepository orderRepository;
    private final KafkaTemplate<String, OrderPlacedEvent> kafkaTemplate;
    private final WebClient.Builder webClientBuilder;

    public OrderService(OrderRepository orderRepository,
                        KafkaTemplate<String, OrderPlacedEvent> kafkaTemplate,
                        WebClient.Builder webClientBuilder) {
        this.orderRepository = orderRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.webClientBuilder = webClientBuilder;
    }

    @Transactional
    @CacheEvict(value = ORDERS_CACHE, key = "#request.userId")
    public OrderResponse placeOrder(CreateOrderRequest request) {
        log.info("Placing order for user: {}", request.getUserId());

        List<ProductResponse> products = fetchProductsWithCircuitBreaker(request);
        List<OrderItem> items = buildOrderItems(request, products);
        BigDecimal total = items.stream()
                .map(OrderItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Order order = Order.builder()
                .userId(request.getUserId())
                .items(items)
                .status(OrderStatus.PENDING)
                .totalAmount(total)
                .build();

        items.forEach(item -> item.setOrder(order));
        Order savedOrder = orderRepository.save(order);
        log.info("Order saved with ID: {}", savedOrder.getId());

        publishOrderPlacedEvent(savedOrder, request.getUserEmail());

        savedOrder.setStatus(OrderStatus.CONFIRMED);
        orderRepository.save(savedOrder);

        return mapToResponse(savedOrder);
    }

    @CircuitBreaker(name = "product-service", fallbackMethod = "fetchProductsFallback")
    @Retry(name = "product-service")
    private List<ProductResponse> fetchProductsWithCircuitBreaker(CreateOrderRequest request) {
        return request.getItems().stream()
                .map(item -> webClientBuilder.build()
                        .get()
                        .uri("http://product-service/api/v1/products/{id}", item.getProductId())
                        .retrieve()
                        .bodyToMono(ProductResponse.class)
                        .block())
                .toList();
    }

    private List<ProductResponse> fetchProductsFallback(CreateOrderRequest request, Throwable t) {
        log.warn("Product service unavailable, fallback triggered: {}", t.getMessage());
        throw new RuntimeException("Product service temporarily unavailable. Please try again.");
    }

    @Cacheable(value = ORDERS_CACHE, key = "#userId")
    public List<OrderResponse> getOrdersByUser(String userId) {
        log.info("Fetching orders for user: {}", userId);
        return orderRepository.findByUserId(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Cacheable(value = "order", key = "#orderId")
    public OrderResponse getOrderById(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found: " + orderId));
        return mapToResponse(order);
    }

    @Transactional
    @CacheEvict(value = {"orders", "order"}, allEntries = true)
    public OrderResponse cancelOrder(String orderId, String userId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found: " + orderId));

        if (!order.getUserId().equals(userId)) {
            throw new SecurityException("Not authorized to cancel this order");
        }
        if (order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED) {
            throw new IllegalStateException("Cannot cancel order in status: " + order.getStatus());
        }

        order.setStatus(OrderStatus.CANCELLED);
        return mapToResponse(orderRepository.save(order));
    }

    private void publishOrderPlacedEvent(Order order, String userEmail) {
        try {
            OrderPlacedEvent event = OrderPlacedEvent.builder()
                    .orderId(order.getId())
                    .userId(order.getUserId())
                    .userEmail(userEmail)
                    .totalAmount(order.getTotalAmount())
                    .placedAt(LocalDateTime.now())
                    .eventId(UUID.randomUUID().toString())
                    .items(order.getItems().stream()
                            .map(i -> OrderPlacedEvent.OrderItemEvent.builder()
                                    .productId(i.getProductId())
                                    .productName(i.getProductName())
                                    .quantity(i.getQuantity())
                                    .unitPrice(i.getUnitPrice())
                                    .build())
                            .toList())
                    .build();

            kafkaTemplate.send(ORDER_PLACED_TOPIC, order.getId(), event)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("Failed to publish event for order {}: {}", order.getId(), ex.getMessage());
                        } else {
                            log.info("OrderPlacedEvent published for order: {}", order.getId());
                        }
                    });
        } catch (Exception e) {
            log.error("Error publishing event: {}", e.getMessage());
        }
    }

    private List<OrderItem> buildOrderItems(CreateOrderRequest request, List<ProductResponse> products) {
        return request.getItems().stream()
                .map(itemReq -> {
                    ProductResponse product = products.stream()
                            .filter(p -> p.getId().equals(itemReq.getProductId()))
                            .findFirst()
                            .orElseThrow(() -> new RuntimeException("Product not found: " + itemReq.getProductId()));

                    BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(itemReq.getQuantity()));
                    return OrderItem.builder()
                            .productId(product.getId())
                            .productName(product.getName())
                            .quantity(itemReq.getQuantity())
                            .unitPrice(product.getPrice())
                            .subtotal(subtotal)
                            .build();
                })
                .toList();
    }

    private OrderResponse mapToResponse(Order order) {
        return OrderResponse.builder()
                .id(order.getId())
                .userId(order.getUserId())
                .status(order.getStatus())
                .totalAmount(order.getTotalAmount())
                .createdAt(order.getCreatedAt())
                .items(order.getItems().stream()
                        .map(i -> OrderItemResponse.builder()
                                .productId(i.getProductId())
                                .productName(i.getProductName())
                                .quantity(i.getQuantity())
                                .unitPrice(i.getUnitPrice())
                                .subtotal(i.getSubtotal())
                                .build())
                        .toList())
                .build();
    }
}
