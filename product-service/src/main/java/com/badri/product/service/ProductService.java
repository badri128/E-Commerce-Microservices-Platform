package com.badri.product.service;

import com.badri.product.dto.ProductDto.*;
import com.badri.product.entity.Product;
import com.badri.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Product Service with multi-level caching strategy.
 *
 * Interview point: We use two cache levels:
 * - Caffeine (L1, local, in-process): sub-millisecond reads, max 500 entries, 60s TTL
 * - Redis (L2, distributed): shared across all instances, 10min TTL
 *
 * Cache hit order: L1 → L2 → DB
 * This cuts DB load significantly for popular product reads.
 *
 * Trade-off: L1 can be stale across instances for up to 60s.
 * Acceptable for product catalog (eventual consistency is fine).
 * NOT acceptable for inventory/stock — those bypass cache entirely.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService {

    private final ProductRepository productRepository;

    @Cacheable(value = "products", key = "#id")
    public ProductResponse getProductById(String id) {
        log.info("Cache miss — fetching product from DB: {}", id);
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found: " + id));
        return mapToResponse(product);
    }

    public Page<ProductResponse> getAllProducts(Pageable pageable) {
        return productRepository.findAll(pageable).map(this::mapToResponse);
    }

    @Transactional
    @CachePut(value = "products", key = "#result.id")
    public ProductResponse createProduct(CreateProductRequest request) {
        Product product = Product.builder()
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .stock(request.getStock())
                .category(request.getCategory())
                .build();
        return mapToResponse(productRepository.save(product));
    }

    @Transactional
    @CachePut(value = "products", key = "#id")
    public ProductResponse updateProduct(String id, UpdateProductRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found: " + id));

        if (request.getName() != null) product.setName(request.getName());
        if (request.getPrice() != null) product.setPrice(request.getPrice());
        if (request.getStock() != null) product.setStock(request.getStock());

        return mapToResponse(productRepository.save(product));
    }

    @Transactional
    @CacheEvict(value = "products", key = "#id")
    public void deleteProduct(String id) {
        productRepository.deleteById(id);
        log.info("Product deleted and cache evicted: {}", id);
    }

    /**
     * Stock check — NEVER cached because stock changes frequently.
     * Interview point: Caching stock would lead to overselling.
     */
    @Transactional
    public boolean checkAndReduceStock(String productId, int quantity) {
        int updated = productRepository.reduceStock(productId, quantity);
        return updated > 0;
    }

    private ProductResponse mapToResponse(Product p) {
        return ProductResponse.builder()
                .id(p.getId())
                .name(p.getName())
                .description(p.getDescription())
                .price(p.getPrice())
                .stock(p.getStock())
                .category(p.getCategory())
                .createdAt(p.getCreatedAt())
                .build();
    }
}
