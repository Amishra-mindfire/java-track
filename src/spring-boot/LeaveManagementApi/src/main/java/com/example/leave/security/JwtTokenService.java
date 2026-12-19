package com.example.leave.security;

import java.time.Clock;
import java.time.Instant;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import com.example.leave.config.SecurityProperties;
import com.example.leave.dto.TokenResponse;
import com.example.leave.entity.Role;

/**
 * Creates the signed token a user receives when logging in.
 * <p>
 * The token holds the employee ID and the role, so a request needs no database lookup to find out who
 * sent it. It holds nothing secret: anyone can read a JWT, the signature only stops changes to it.
 */
@Component
public class JwtTokenService {

    /** Name of the claim that holds the role. */
    public static final String ROLE_CLAIM = "role";

    private final JwtEncoder encoder;
    private final SecurityProperties properties;
    private final Clock clock;

    /**
     * @param encoder    signs the tokens
     * @param properties validity and issuer
     * @param clock      the current time
     */
    public JwtTokenService(JwtEncoder encoder, SecurityProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * @param employeeId whose token it is
     * @param role       their role
     * @return the token and how long it is valid
     */
    public TokenResponse issue(Long employeeId, Role role) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .issuedAt(now)
                .expiresAt(now.plus(properties.tokenValidity()))
                .subject(employeeId.toString())
                .claim(ROLE_CLAIM, role.name())
                .build();
        // The algorithm must be named, because the encoder would otherwise expect an RSA key.
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(token, "Bearer", properties.tokenValidity().toSeconds());
    }
}
