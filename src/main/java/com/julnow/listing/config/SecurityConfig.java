package com.julnow.listing.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

import com.julnow.listing.common.RestAccessDeniedHandler;
import com.julnow.listing.common.RestAuthenticationEntryPoint;
import com.julnow.listing.security.GatewayHeadersFilter;
import com.julnow.listing.security.InternalSecretFilter;

@Configuration
// Endpoints check the role or a permission with @PreAuthorize("hasRole('OWNER')")
@EnableMethodSecurity
public class SecurityConfig {

    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    public SecurityConfig(RestAuthenticationEntryPoint authenticationEntryPoint,
                          RestAccessDeniedHandler accessDeniedHandler) {
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    // Calls from other services. Only the secret counts here, the X-User-* headers are not read
    @Bean
    @Order(1)
    public SecurityFilterChain internalFilterChain(HttpSecurity http,
                                                   @Value("${julnow.internal.secret}") String secret) throws Exception {
        http
                .securityMatcher("/internal/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors
                        // 403 also without any login, a service has no login to try again with
                        .authenticationEntryPoint((request, response, e) -> accessDeniedHandler
                                .handle(request, response, new AccessDeniedException("Wrong internal secret")))
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterBefore(new InternalSecretFilter(secret), AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated());

        return http.build();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                // No session, every request carries its own token
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                // The gateway already checked the token, the user comes in the X-User-* headers
                .addFilterBefore(new GatewayHeadersFilter(), AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                // Spring forwards errors to /error, it must stay open
                                "/error",
                                "/actuator/health",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs/**"
                        ).permitAll()
                        // Guests can browse. Numeric id only, so /api/listings/mine never matches
                        .requestMatchers(HttpMethod.GET,
                                "/api/categories",
                                "/api/listings",
                                "/api/listings/{id:\\d+}",
                                "/api/listings/photos/*"
                        ).permitAll()
                        // Owner endpoints: the role is checked here, so 403 comes before a 400 for the body
                        .requestMatchers("/api/listings/mine", "/api/listings/mine/**").hasRole("OWNER")
                        .requestMatchers(HttpMethod.POST,
                                "/api/listings",
                                "/api/listings/{id:\\d+}/resubmit",
                                "/api/listings/{id:\\d+}/photos"
                        ).hasRole("OWNER")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/listings/{id:\\d+}",
                                "/api/listings/{id:\\d+}/photos/order"
                        ).hasRole("OWNER")
                        .requestMatchers(HttpMethod.DELETE, "/api/listings/{id:\\d+}/photos/{photoId:\\d+}")
                                .hasRole("OWNER")
                        // Wishlist: an owner is an upgraded tenant, so both can save
                        .requestMatchers(HttpMethod.GET, "/api/listings/wishlist", "/api/listings/wishlist/ids")
                                .hasAnyRole("TENANT", "OWNER")
                        .requestMatchers(HttpMethod.PUT, "/api/listings/{id:\\d+}/wishlist")
                                .hasAnyRole("TENANT", "OWNER")
                        .requestMatchers(HttpMethod.DELETE, "/api/listings/{id:\\d+}/wishlist")
                                .hasAnyRole("TENANT", "OWNER")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated());

        return http.build();
    }
}
