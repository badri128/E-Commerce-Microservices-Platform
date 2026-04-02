package com.badri.order.dto;

import com.badri.order.entity.OrderStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class OrderDto {

    public static class CreateOrderRequest {
        @NotBlank private String userId;
        @NotBlank private String userEmail;
        @NotEmpty private List<OrderItemRequest> items;

        public CreateOrderRequest() {}
        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }
        public String getUserEmail() { return userEmail; }
        public void setUserEmail(String userEmail) { this.userEmail = userEmail; }
        public List<OrderItemRequest> getItems() { return items; }
        public void setItems(List<OrderItemRequest> items) { this.items = items; }
    }

    public static class OrderItemRequest {
        @NotBlank private String productId;
        @Min(1) private Integer quantity;

        public OrderItemRequest() {}
        public String getProductId() { return productId; }
        public void setProductId(String productId) { this.productId = productId; }
        public Integer getQuantity() { return quantity; }
        public void setQuantity(Integer quantity) { this.quantity = quantity; }
    }

    public static class OrderResponse {
        private String id;
        private String userId;
        private OrderStatus status;
        private BigDecimal totalAmount;
        private LocalDateTime createdAt;
        private List<OrderItemResponse> items;

        public OrderResponse() {}
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }
        public OrderStatus getStatus() { return status; }
        public void setStatus(OrderStatus status) { this.status = status; }
        public BigDecimal getTotalAmount() { return totalAmount; }
        public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
        public List<OrderItemResponse> getItems() { return items; }
        public void setItems(List<OrderItemResponse> items) { this.items = items; }

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private final OrderResponse r = new OrderResponse();
            public Builder id(String v) { r.id = v; return this; }
            public Builder userId(String v) { r.userId = v; return this; }
            public Builder status(OrderStatus v) { r.status = v; return this; }
            public Builder totalAmount(BigDecimal v) { r.totalAmount = v; return this; }
            public Builder createdAt(LocalDateTime v) { r.createdAt = v; return this; }
            public Builder items(List<OrderItemResponse> v) { r.items = v; return this; }
            public OrderResponse build() { return r; }
        }
    }

    public static class OrderItemResponse {
        private String productId;
        private String productName;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal subtotal;

        public OrderItemResponse() {}
        public String getProductId() { return productId; }
        public void setProductId(String v) { this.productId = v; }
        public String getProductName() { return productName; }
        public void setProductName(String v) { this.productName = v; }
        public Integer getQuantity() { return quantity; }
        public void setQuantity(Integer v) { this.quantity = v; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public void setUnitPrice(BigDecimal v) { this.unitPrice = v; }
        public BigDecimal getSubtotal() { return subtotal; }
        public void setSubtotal(BigDecimal v) { this.subtotal = v; }

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private final OrderItemResponse r = new OrderItemResponse();
            public Builder productId(String v) { r.productId = v; return this; }
            public Builder productName(String v) { r.productName = v; return this; }
            public Builder quantity(Integer v) { r.quantity = v; return this; }
            public Builder unitPrice(BigDecimal v) { r.unitPrice = v; return this; }
            public Builder subtotal(BigDecimal v) { r.subtotal = v; return this; }
            public OrderItemResponse build() { return r; }
        }
    }

    public static class ProductResponse {
        private String id;
        private String name;
        private BigDecimal price;
        private Integer stock;

        public ProductResponse() {}
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public BigDecimal getPrice() { return price; }
        public void setPrice(BigDecimal price) { this.price = price; }
        public Integer getStock() { return stock; }
        public void setStock(Integer stock) { this.stock = stock; }
    }
}
