package com.example.leave.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.example.leave.controller.AuthController;
import com.example.leave.controller.EmployeeController;
import com.example.leave.dto.ChangePasswordRequest;
import com.example.leave.dto.TokenResponse;
import com.example.leave.entity.Role;
import com.example.leave.exception.InvalidCredentialsException;
import com.example.leave.service.AuthService;
import com.example.leave.service.EmployeeService;
import com.example.leave.support.ControllerTestConfig;
import com.example.leave.support.TestTokens;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * Tests successful and failed authentication: logging in, and which tokens the API accepts.
 */
@WebMvcTest({AuthController.class, EmployeeController.class})
@Import(ControllerTestConfig.class)
@ActiveProfiles("test")
class AuthenticationTest {

    private static final String PROTECTED = "/api/employees/5";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtEncoder encoder;

    @Autowired
    private TestTokens tokens;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private EmployeeService employeeService;

    @Test
    void loginIsOpenAndReturnsAToken() throws Exception {
        when(authService.login(any())).thenReturn(new TokenResponse("abc", "Bearer", 1800));

        mvc.perform(login("asha@example.com", "Secret@123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("abc"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800));
    }

    @Test
    void wrongCredentialsGive401() throws Exception {
        when(authService.login(any())).thenThrow(new InvalidCredentialsException());

        mvc.perform(login("asha@example.com", "Wrong@123"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Email or password is incorrect."));
    }

    @Test
    void loginWithoutPasswordGives400() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"a@b.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").value("Password is required"));
        verifyNoInteractions(authService);
    }

    @Test
    void passwordCanBeChangedOnlyWithAToken() throws Exception {
        String body = """
                {"currentPassword": "Secret@123", "newPassword": "Changed@456"}""";

        mvc.perform(put("/api/auth/password").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(authService);

        mvc.perform(put("/api/auth/password").with(tokens.as(5L, Role.EMPLOYEE))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNoContent());
        verify(authService).changePassword(new AuthenticatedUser(5L, Role.EMPLOYEE),
                new ChangePasswordRequest("Secret@123", "Changed@456"));
    }

    @Test
    void requestWithoutTokenGives401InTheUsualFormat() throws Exception {
        mvc.perform(get(PROTECTED))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.title").value("Not authenticated"))
                .andExpect(jsonPath("$.instance").value(PROTECTED));
        verifyNoInteractions(employeeService);
    }

    @Test
    void validTokenIsAccepted() throws Exception {
        mvc.perform(get(PROTECTED).with(tokens.as(1L, Role.ADMIN))).andExpect(status().isOk());
    }

    @Test
    void malformedExpiredForgedAndForeignTokensAreRefused() throws Exception {
        Instant now = Instant.now();
        String expired = sign(encoder, "leave-management-api", now.minus(Duration.ofHours(2)), now.minus(Duration.ofHours(1)));
        String otherIssuer = sign(encoder, "someone-else", now, now.plus(Duration.ofHours(1)));
        JwtEncoder otherKey = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(
                Base64.getDecoder().decode("YW5vdGhlci1rZXktdGhhdC10aGUtYXBpLWRvZXMtbm90LWtub3c="), "HmacSHA256")));
        String forged = sign(otherKey, "leave-management-api", now, now.plus(Duration.ofHours(1)));

        for (String token : new String[] {"not-a-token", expired, otherIssuer, forged}) {
            mvc.perform(get(PROTECTED).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.title").value("Not authenticated"));
        }
        verifyNoInteractions(employeeService);
    }

    private static String sign(JwtEncoder encoder, String issuer, Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).issuedAt(issuedAt).expiresAt(expiresAt)
                .subject("1").claim("role", "ADMIN").build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private static MockHttpServletRequestBuilder login(String email, String password) {
        return post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password));
    }
}
