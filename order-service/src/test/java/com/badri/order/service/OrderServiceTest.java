package com.badri.order.service;

import com.badri.order.dto.OrderDto.*;
import com.badri.order.entity.Order;
import com.badri.order.entity.OrderItem;
import com.badri.order.entity.OrderStatus;
import com.badri.order.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.reactive.function.client.WebClient;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private KafkaTemplate<String, Object> kafkaTemplate;
    @Mock private WebClient.Builder webClientBuilder;
    @InjectMocks private OrderService orderService;

    private Order mockOrder;

    @BeforeEach
    void setUp() {
        OrderItem item = OrderItem.builder()
                .id("item-1")
                .productId("prod-1")
                .productName("Test Product")
                .quantity(2)
                .unitPrice(new BigDecimal("100.00"))
                .subtotal(new BigDecimal("200.00"))
                .build();

        mockOrder = Order.builder()
                .id("order-1")
                .userId("user-1")
                .status(OrderStatus.CONFIRMED)
                .totalAmount(new BigDecimal("200.00"))
                .items(List.of(item))
                .build();

        try {
            var field = Order.class.getDeclaredField("createdAt");
            field.setAccessible(true);
            field.set(mockOrder, LocalDateTime.now());
        } catch (Exception ignored) {}
    }

    @Test
    @DisplayName("Should return order when found by ID")
    void shouldReturnOrderById() {
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(mockOrder));

        OrderResponse response = orderService.getOrderById("order-1");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo("order-1");
        assertThat(response.getTotalAmount()).isEqualByComparingTo("200.00");
        assertThat(response.getItems()).hasSize(1);

        verify(orderRepository, times(1)).findById("order-1");
    }

    @Test
    @DisplayName("Should throw exception when order not found")
    void shouldThrowWhenOrderNotFound() {
        when(orderRepository.findById("nonexistent")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrderById("nonexistent"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Order not found");
    }

    @Test
    @DisplayName("Should cancel order when status is CONFIRMED")
    void shouldCancelConfirmedOrder() {
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(mockOrder));
        when(orderRepository.save(any(Order.class))).thenReturn(mockOrder);

        orderService.cancelOrder("order-1", "user-1");

        assertThat(mockOrder.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    @DisplayName("Should reject cancellation for wrong user")
    void shouldRejectCancellationForWrongUser() {
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(mockOrder));

        assertThatThrownBy(() -> orderService.cancelOrder("order-1", "wrong-user"))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Not authorized");
    }

    @Test
    @DisplayName("Should fetch all orders for a user")
    void shouldFetchOrdersByUser() {
        when(orderRepository.findByUserId("user-1")).thenReturn(List.of(mockOrder));

        List<OrderResponse> orders = orderService.getOrdersByUser("user-1");

        assertThat(orders).hasSize(1);
        assertThat(orders.get(0).getId()).isEqualTo("order-1");
    }
}
