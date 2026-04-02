package com.badri.order.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class OrderPlacedEvent {
    private String orderId;
    private String userId;
    private String userEmail;
    private BigDecimal totalAmount;
    private List<OrderItemEvent> items;
    private LocalDateTime placedAt;
    private String eventId;

    public OrderPlacedEvent() {}

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public List<OrderItemEvent> getItems() { return items; }
    public void setItems(List<OrderItemEvent> items) { this.items = items; }
    public LocalDateTime getPlacedAt() { return placedAt; }
    public void setPlacedAt(LocalDateTime placedAt) { this.placedAt = placedAt; }
    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final OrderPlacedEvent e = new OrderPlacedEvent();
        public Builder orderId(String v) { e.orderId = v; return this; }
        public Builder userId(String v) { e.userId = v; return this; }
        public Builder userEmail(String v) { e.userEmail = v; return this; }
        public Builder totalAmount(BigDecimal v) { e.totalAmount = v; return this; }
        public Builder items(List<OrderItemEvent> v) { e.items = v; return this; }
        public Builder placedAt(LocalDateTime v) { e.placedAt = v; return this; }
        public Builder eventId(String v) { e.eventId = v; return this; }
        public OrderPlacedEvent build() { return e; }
    }

    public static class OrderItemEvent {
        private String productId;
        private String productName;
        private Integer quantity;
        private BigDecimal unitPrice;

        public OrderItemEvent() {}
        public String getProductId() { return productId; }
        public void setProductId(String v) { this.productId = v; }
        public String getProductName() { return productName; }
        public void setProductName(String v) { this.productName = v; }
        public Integer getQuantity() { return quantity; }
        public void setQuantity(Integer v) { this.quantity = v; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public void setUnitPrice(BigDecimal v) { this.unitPrice = v; }

        public static Builder builder() { return new Builder(); }

        public static class Builder {
            private final OrderItemEvent e = new OrderItemEvent();
            public Builder productId(String v) { e.productId = v; return this; }
            public Builder productName(String v) { e.productName = v; return this; }
            public Builder quantity(Integer v) { e.quantity = v; return this; }
            public Builder unitPrice(BigDecimal v) { e.unitPrice = v; return this; }
            public OrderItemEvent build() { return e; }
        }
    }
}
