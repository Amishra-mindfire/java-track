package com.example.banking.common.web;

import org.springframework.core.MethodParameter;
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
 * parameter; this one answers for {@code Caller}. Controllers therefore never deal with how the
 * user was identified.
 * <p>
 * <b>Temporary version:</b> until JWT security is added, the caller is read from the
 * {@code X-Customer-Id} and {@code X-Role} request headers. This is for local testing only and
 * trusts the client completely.
 */
@Component
public class CallerArgumentResolver implements HandlerMethodArgumentResolver {

    /**
     * @param parameter a controller method parameter
     * @return true for parameters of type {@link Caller}
     */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return Caller.class.equals(parameter.getParameterType());
    }

    /**
     * Builds the caller from the request headers.
     *
     * @return the current caller
     * @throws NotAuthenticatedException if no identity headers were sent
     */
    @Override
    public Caller resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        String role = webRequest.getHeader("X-Role");
        String customerId = webRequest.getHeader("X-Customer-Id");
        if ("ADMIN".equalsIgnoreCase(role)) {
            return new Caller("admin", null, Role.ADMIN);
        }
        if (customerId == null || customerId.isBlank()) {
            throw new NotAuthenticatedException("Send the X-Customer-Id header to identify yourself.");
        }
        return new Caller(customerId, customerId.trim(), Role.CUSTOMER);
    }
}
