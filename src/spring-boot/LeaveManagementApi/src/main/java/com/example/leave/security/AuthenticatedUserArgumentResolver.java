package com.example.leave.security;

import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.example.leave.entity.Role;

/**
 * Fills controller parameters of type {@link AuthenticatedUser} from the request's token, so controllers
 * do not read the security context themselves.
 */
public class AuthenticatedUserArgumentResolver implements HandlerMethodArgumentResolver {

    /** {@inheritDoc} */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == AuthenticatedUser.class;
    }

    /** {@inheritDoc} */
    @Override
    public AuthenticatedUser resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                             NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new AuthenticationCredentialsNotFoundException("No token");
        }
        return new AuthenticatedUser(Long.valueOf(jwt.getSubject()),
                Role.valueOf(jwt.getClaimAsString(JwtTokenService.ROLE_CLAIM)));
    }
}
