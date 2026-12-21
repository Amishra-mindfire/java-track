package com.example.leave.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import com.example.leave.security.JwtTokenService;
import com.example.leave.security.ProblemDetailSecurityHandler;

/**
 * Who may call what.
 * <p>
 * Every request needs a valid token, except logging in, the health check and the API documentation. Which role may use an
 * endpoint is declared on the endpoint with {@code @PreAuthorize}, which {@code @EnableMethodSecurity}
 * turns on; whose data a user may see is checked in the services.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * @param http    Spring Security's builder
     * @param handler writes 401 and 403 responses in the API's error format
     * @return the security rules
     * @throws Exception if the rules cannot be built
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ProblemDetailSecurityHandler handler)
            throws Exception {
        return http
                // CSRF protects browser cookies. This API uses no cookies, only tokens in a header.
                .csrf(AbstractHttpConfigurer::disable)
                // No server session: every request proves who it is with its token.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/error").permitAll()
                        // The API documentation. PROD switches it off, so there these addresses find nothing.
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(server -> server
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter()))
                        .authenticationEntryPoint(handler)
                        .accessDeniedHandler(handler))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(handler)
                        .accessDeniedHandler(handler))
                .build();
    }

    /** Turns the token's role claim, e.g. {@code MANAGER}, into the authority {@code ROLE_MANAGER}. */
    private static JwtAuthenticationConverter roleConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(JwtTokenService.ROLE_CLAIM);
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}
