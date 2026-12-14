package com.example.banking.config;

import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.example.banking.security.CallerArgumentResolver;

/**
 * Spring MVC customisation: registers {@link CallerArgumentResolver} so controllers can take a
 * {@code Caller} parameter.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final CallerArgumentResolver callerArgumentResolver;

    /**
     * @param callerArgumentResolver resolver that supplies the current caller
     */
    public WebConfig(CallerArgumentResolver callerArgumentResolver) {
        this.callerArgumentResolver = callerArgumentResolver;
    }

    /**
     * Adds the caller resolver to Spring MVC's list of argument resolvers.
     *
     * @param resolvers the list Spring MVC will use
     */
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(callerArgumentResolver);
    }
}
