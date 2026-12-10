package com.example.banking.auth.config;

import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.example.banking.common.logging.AuthenticatedUserMdcFilter;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * Spring Security setup: stateless JWT authentication through the OAuth2 resource server.
 * <p>
 * Flow: {@code POST /api/auth/login} checks the password and returns a token signed with the
 * secret key ({@link JwtEncoder}). Every other request sends it as {@code Authorization: Bearer <token>};
 * the resource server's filter verifies the signature, expiry and issuer ({@link JwtDecoder}) and,
 * if valid, puts an authenticated user with the token's roles into the security context.
 * <p>
 * {@code @EnableMethodSecurity} turns on {@code @PreAuthorize} on controller methods, where each
 * endpoint states which role it needs.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /** Name of the token claim holding the user's roles, e.g. {@code ["CUSTOMER"]}. */
    public static final String ROLES_CLAIM = "roles";

    /** Name of the token claim holding a customer's ID. */
    public static final String CUSTOMER_ID_CLAIM = "customerId";

    /**
     * The security filter chain applied to every HTTP request.
     *
     * @param http                builder for the chain
     * @param exceptionResolver   Spring MVC's exception resolver, used to send 401/403 errors in the
     *                            same ProblemDetail format as every other error
     * @return the configured chain
     * @throws Exception if the configuration is invalid
     */
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        ProblemDetailSecurityHandler errorHandler = new ProblemDetailSecurityHandler(exceptionResolver);

        http
                // CSRF protects cookie-based sessions. This API uses no cookies: the token must be
                // added to each request by the client, which a forged cross-site request cannot do.
                .csrf(csrf -> csrf.disable())
                // No HTTP session: every request is authenticated by its own token.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // The H2 console runs in frames from this same origin.
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        // API documentation: the OpenAPI JSON and the Swagger UI page and its assets.
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .requestMatchers("/h2-console/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        // Everything else needs a valid token; @PreAuthorize then checks the role.
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                // Once the token is verified, put the user name into the logging context (MDC).
                .addFilterAfter(new AuthenticatedUserMdcFilter(), BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    /**
     * Turns the token's {@code roles} claim into Spring Security authorities, so
     * {@code ["ADMIN"]} becomes {@code ROLE_ADMIN} and {@code hasRole('ADMIN')} matches it.
     *
     * @return the converter used by the resource server
     */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(ROLES_CLAIM);
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    /**
     * The HMAC-SHA256 key shared by the encoder and decoder.
     *
     * @param properties security settings holding the base64 secret
     * @return the key
     * @throws IllegalStateException if the secret is shorter than 256 bits, which HS256 requires
     */
    @Bean
    public SecretKey jwtSigningKey(SecurityProperties properties) {
        byte[] keyBytes = Base64.getDecoder().decode(properties.jwtSecret());
        if (keyBytes.length < 32) {
            throw new IllegalStateException("banking.security.jwt-secret must be at least 256 bits (32 bytes)");
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    /**
     * Signs the tokens issued at login.
     *
     * @param signingKey the shared secret key
     * @return a Nimbus-based encoder
     */
    @Bean
    public JwtEncoder jwtEncoder(SecretKey signingKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(signingKey));
    }

    /**
     * Verifies incoming tokens: signature with the same key, expiry ({@code exp}) and issuer
     * ({@code iss}). Any failure makes the request unauthenticated (401).
     *
     * @param signingKey the shared secret key
     * @param properties security settings holding the expected issuer
     * @return a Nimbus-based decoder
     */
    @Bean
    public JwtDecoder jwtDecoder(SecretKey signingKey, SecurityProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(signingKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.issuer()));
        return decoder;
    }

    /**
     * Hashes passwords with BCrypt: slow on purpose and salted per password, so a stolen table of
     * hashes is very expensive to crack.
     *
     * @return the password encoder
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
