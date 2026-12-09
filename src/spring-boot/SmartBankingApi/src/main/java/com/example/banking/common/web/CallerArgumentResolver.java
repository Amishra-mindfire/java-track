package com.example.banking.common.web;

import java.util.List;

import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.example.banking.common.security.Caller;
import com.example.banking.common.security.NotAuthenticatedException;
import com.example.banking.common.security.Role;

/**
 * Lets a controller method declare a {@link Caller} parameter and receive the current user.
 * <p>
 * Spring MVC asks every registered {@link HandlerMethodArgumentResolver} whether it can supply a
 * parameter; this one answers for {@code Caller}. It reads the JWT that the security filter has
 * already verified and stored in the {@link SecurityContextHolder}, and copies its claims
 * ({@code sub}, {@code customerId}, {@code roles}) into a {@code Caller}. Controllers and services
 * therefore never deal with tokens.
 */
@Component
public class CallerArgumentResolver implements HandlerMethodArgumentResolver {

    /** Must match {@code SecurityConfig.ROLES_CLAIM}; repeated here so common does not depend on auth. */
    private static final String ROLES_CLAIM = "roles";

    /** Must match {@code SecurityConfig.CUSTOMER_ID_CLAIM}. */
    private static final String CUSTOMER_ID_CLAIM = "customerId";

    /**
     * @param parameter a controller method parameter
     * @return true for parameters of type {@link Caller}
     */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return Caller.class.equals(parameter.getParameterType());
    }

    /**
     * Builds the caller from the verified token.
     *
     * @return the current caller
     * @throws NotAuthenticatedException if the request is not authenticated with a JWT (cannot happen
     *         for endpoints that require authentication, which is all of them except login and register)
     */
    @Override
    public Caller resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new NotAuthenticatedException("A valid access token is required.");
        }
        Jwt jwt = jwtAuthentication.getToken();
        List<String> roles = jwt.getClaimAsStringList(ROLES_CLAIM);
        Role role = roles != null && roles.contains(Role.ADMIN.name()) ? Role.ADMIN : Role.CUSTOMER;
        return new Caller(jwt.getSubject(), jwt.getClaimAsString(CUSTOMER_ID_CLAIM), role);
    }
}
