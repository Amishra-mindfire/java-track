package com.example.leave.support;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

import com.example.leave.config.AppProperties;
import com.example.leave.config.ClockConfig;
import com.example.leave.config.JwtConfig;
import com.example.leave.config.SecurityConfig;
import com.example.leave.config.SecurityProperties;
import com.example.leave.security.JwtTokenService;
import com.example.leave.security.ProblemDetailSecurityHandler;

/**
 * The real security setup for {@code @WebMvcTest} tests. Such tests start only the web layer, which
 * leaves out these classes; without them every request would meet Spring's default security instead of
 * the application's rules. {@link TestTokens} creates tokens for the requests.
 */
@TestConfiguration
@Import({SecurityConfig.class, JwtConfig.class, ClockConfig.class, JwtTokenService.class,
        ProblemDetailSecurityHandler.class, TestTokens.class})
@EnableConfigurationProperties({AppProperties.class, SecurityProperties.class})
public class ControllerTestConfig {
}
