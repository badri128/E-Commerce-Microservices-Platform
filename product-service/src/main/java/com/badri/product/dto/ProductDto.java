package com.badri.product.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ProductDto {

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CreateProductRequest {
        @NotBlank private String name;
        private String description;
        @NotNull @Min(0) private BigDecimal price;
        @NotNull @Min(0) private Integer stock;
        private String category;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class UpdateProductRequest {
        private String name;
        private BigDecimal price;
        private Integer stock;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ProductResponse {
        private String id;
        private String name;
        private String description;
        private BigDecimal price;
        private Integer stock;
        private String category;
        private LocalDateTime createdAt;
    }
}
