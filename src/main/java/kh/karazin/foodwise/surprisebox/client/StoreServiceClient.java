package kh.karazin.foodwise.surprisebox.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import kh.karazin.foodwise.common.dto.internal.InternalLocationDto;
import kh.karazin.foodwise.common.dto.internal.InternalStoreDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/**
 * Client for fetching store information from store-service.
 * Uses RestClient with load balancing and circuit breaker.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StoreServiceClient {

    private final RestClient storeRestClient;

    /**
     * Fetch store info for denormalization into surprise box.
     * Falls back to {@code null} on failure.
     */
    @CircuitBreaker(name = "storeServiceCircuitBreaker", fallbackMethod = "fetchStoreInfoFallback")
    public StoreInfo fetchStoreInfo(UUID storeId) {
        InternalStoreDto store = storeRestClient.get()
                .uri("/internal/stores/{storeId}", storeId)
                .retrieve()
                .body(InternalStoreDto.class);

        if (store == null) {
            return null;
        }

        InternalLocationDto location = store.location();
        Double latitude = location != null ? location.latitude() : null;
        Double longitude = location != null ? location.longitude() : null;

        return new StoreInfo(store.name(), latitude, longitude);
    }

    @SuppressWarnings("unused")
    private StoreInfo fetchStoreInfoFallback(UUID storeId, Throwable t) {
        log.warn("Circuit breaker fallback for store {}: {}", storeId, t.getMessage());
        return null;
    }

    /**
     * Store information used for denormalization.
     */
    public record StoreInfo(String name, Double latitude, Double longitude) {
    }
}
