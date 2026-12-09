package com.example.banking.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.example.banking.auth.config.SecurityConfig;
import com.example.banking.auth.config.SecurityProperties;
import com.example.banking.auth.dto.TokenResponse;
import com.example.banking.auth.model.AppUser;

/**
 * Issues signed JWTs for logged-in users.
 * <p>
 * A token is three base64 parts, {@code header.claims.signature}. The claims say who the user is
 * ({@code sub}), what they may do ({@code roles}), which customer they are ({@code customerId}),
 * who issued the token ({@code iss}) and when it expires ({@code exp}). The signature is an
 * HMAC-SHA256 of the first two parts with the server's secret key, so any change to the claims
 * makes the signature invalid. Claims are readable by anyone, so no secret goes into them.
 */
@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final SecurityProperties properties;
    private final Clock clock;

    /**
     * @param jwtEncoder signs tokens with the secret key
     * @param properties token validity and issuer
     * @param clock      source of the issue time
     */
    public JwtTokenService(JwtEncoder jwtEncoder, SecurityProperties properties, Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * @param user the user who just logged in
     * @return the signed token and its details
     */
    public TokenResponse issueToken(AppUser user) {
        Instant now = clock.instant();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(user.username())
                .issuedAt(now)
                .expiresAt(now.plus(properties.tokenValidity()))
                .claim(SecurityConfig.ROLES_CLAIM, List.of(user.role().name()));
        if (user.customerId() != null) {
            claims.claim(SecurityConfig.CUSTOMER_ID_CLAIM, user.customerId());
        }

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new TokenResponse(token, "Bearer", properties.tokenValidity().toSeconds(),
                user.role().name(), user.customerId());
    }
}
