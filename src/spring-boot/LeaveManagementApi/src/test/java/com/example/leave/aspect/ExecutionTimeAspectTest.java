package com.example.leave.aspect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.example.leave.service.SampleService;

/**
 * Tests {@link ExecutionTimeAspect} on a stand-in service, wrapped in a proxy the way Spring does it. A threshold
 * below zero makes every call "slow", so its line is logged at WARN, which the test output always shows.
 */
@ExtendWith(OutputCaptureExtension.class)
class ExecutionTimeAspectTest {

    /** Even a call that takes 0 ms is longer than this. */
    private static final Duration ALWAYS_SLOW = Duration.ofMillis(-1);

    @Test
    void logsTheMethodAndItsDurationButNotItsArguments(CapturedOutput output) {
        SampleService service = proxy(ALWAYS_SLOW);

        assertThat(service.greet("Secret@123")).isEqualTo("Hello Secret@123");

        assertThat(output).containsPattern("Slow call: SampleService\\.greet took \\d+ ms \\(ok\\)")
                .doesNotContain("Secret@123");
    }

    @Test
    void logsTheExceptionAndPassesItOnUnchanged(CapturedOutput output) {
        SampleService service = proxy(ALWAYS_SLOW);

        assertThatThrownBy(service::fail).isInstanceOf(IllegalStateException.class).hasMessage("boom");

        assertThat(output).containsPattern("SampleService\\.fail took \\d+ ms \\(IllegalStateException\\)");
    }

    @Test
    void fastCallsAreNotWarnings(CapturedOutput output) {
        proxy(Duration.ofMinutes(1)).greet("Asha");

        assertThat(output).doesNotContain("Slow call");
    }

    private static SampleService proxy(Duration threshold) {
        AspectJProxyFactory factory = new AspectJProxyFactory(new SampleService());
        factory.addAspect(new ExecutionTimeAspect(threshold));
        return factory.getProxy();
    }
}
