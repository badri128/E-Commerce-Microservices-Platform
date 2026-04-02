package com.badri.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * API Gateway routing configuration.
 *
 * Interview point: We chose Spring Cloud Gateway over Zuul because:
 * 1. Built on WebFlux (non-blocking, reactive) vs Zuul 1's servlet model
 * 2. Better performance under high load
 * 3. Built-in rate limiting, circuit breaking, retries
 *
 * All requests hit the gateway first — single entry point for:
 * - Authentication (JWT validation)
 * - Rate limiting (per user/IP)
 * - Load balancing (lb:// prefix uses Eureka)
 * - Request/Response transformation
 */
@Configuration
public class GatewayConfig {

    @Bean
    public RouteLocator routeLocator(RouteLocatorBuilder builder) {
        return builder.routes()

                // Identity Service — no auth required
                .route("identity-service", r -> r
                        .path("/api/v1/auth/**")
                        .filters(f -> f
                                .addRequestHeader("X-Gateway-Source", "api-gateway")
                                .circuitBreaker(c -> c
                                        .setName("identity-cb")
                                        .setFallbackUri("forward:/fallback/identity"))
                        )
                        .uri("lb://identity-service"))

                // Product Service
                .route("product-service", r -> r
                        .path("/api/v1/products/**")
                        .filters(f -> f
                                .addRequestHeader("X-Gateway-Source", "api-gateway")
                                .requestRateLimiter(rl -> rl
                                        .setRateLimiter(redisRateLimiter())
                                        .setKeyResolver(userKeyResolver()))
                                .retry(retryConfig -> retryConfig
                                        .setRetries(3)
                                        .setMethods(org.springframework.http.HttpMethod.GET))
                        )
                        .uri("lb://product-service"))

                // Order Service
                .route("order-service", r -> r
                        .path("/api/v1/orders/**")
                        .filters(f -> f
                                .addRequestHeader("X-Gateway-Source", "api-gateway")
                                .circuitBreaker(c -> c
                                        .setName("order-cb")
                                        .setFallbackUri("forward:/fallback/order"))
                        )
                        .uri("lb://order-service"))

                .build();
    }

    @Bean
    public org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter redisRateLimiter() {
        // 10 requests per second, burst of 20
        return new org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter(10, 20, 1);
    }

    @Bean
    public org.springframework.cloud.gateway.filter.ratelimit.KeyResolver userKeyResolver() {
        // Rate limit per user (from JWT) or by IP
        return exchange -> {
            String authHeader = exchange.getRequest().getHeaders().getFirst("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                return reactor.core.publisher.Mono.just(authHeader.substring(7, Math.min(authHeader.length(), 27)));
            }
            return reactor.core.publisher.Mono.just(
                    exchange.getRequest().getRemoteAddress() != null
                            ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                            : "anonymous"
            );
        };
    }
}
