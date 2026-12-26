package com.julnow.listing.client;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.julnow.listing.common.ApiException;
import com.julnow.listing.security.InternalSecretFilter;

@Component
public class AuthClient {

    private static final Logger log = LoggerFactory.getLogger(AuthClient.class);

    private final RestClient restClient;

    public AuthClient(@Value("${julnow.auth-service.url}") String url,
                      @Value("${julnow.internal.secret}") String secret) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder()
                .baseUrl(url)
                .defaultHeader(InternalSecretFilter.INTERNAL_SECRET, secret)
                .requestFactory(requestFactory)
                .build();
    }

    // Without a clear answer nothing may change, so every problem is a 503
    public OwnerPlan getPlan(Long ownerId) {
        OwnerPlan plan;
        try {
            plan = restClient.get().uri("/internal/owners/{id}/plan", ownerId).retrieve().body(OwnerPlan.class);
        } catch (RestClientException e) {
            log.error("Could not get the plan of owner {}", ownerId, e);
            throw unavailable();
        }
        if (plan == null || !plan.isValidFor(ownerId)) {
            log.error("The plan of owner {} came back with missing or wrong fields", ownerId);
            throw unavailable();
        }
        return plan;
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AUTH_SERVICE_UNAVAILABLE",
                "The plan can't be checked now, try again later");
    }
}
