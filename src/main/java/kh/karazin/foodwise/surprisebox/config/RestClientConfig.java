package kh.karazin.foodwise.surprisebox.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * RestClient configuration for inter-service communication.
 * Uses Eureka service names as base URLs — resolved via Docker DNS or Eureka-aware load balancer.
 */
@Configuration
public class RestClientConfig {

    @Value("${services.store-service.url:http://store-service:8083}")
    private String storeServiceUrl;

    @Value("${internal.service.secret}")
    private String internalServiceSecret;

    @Bean
    public RestClient storeRestClient(RestClient.Builder builder) {
        return builder.clone()
                .baseUrl(storeServiceUrl)
                .defaultHeader("X-Internal-Token", internalServiceSecret)
                .build();
    }
}
