package com.example.leave.logging;

import static com.example.leave.logging.RequestLoggingFilter.REQUEST_ID_HEADER;
import static com.example.leave.logging.RequestLoggingFilter.REQUEST_ID_KEY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Unit tests for {@link RequestLoggingFilter}, using Spring's fake request and response objects.
 */
@ExtendWith(OutputCaptureExtension.class)
class RequestLoggingFilterTest {

    private final RequestLoggingFilter filter = new RequestLoggingFilter();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/employees/7");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void theSameNewIdIsInTheLogContextAndTheResponse() throws Exception {
        AtomicReference<String> idDuringRequest = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> idDuringRequest.set(MDC.get(REQUEST_ID_KEY)));

        assertThat(response.getHeader(REQUEST_ID_HEADER)).isNotBlank().isEqualTo(idDuringRequest.get());
        assertThat(MDC.get(REQUEST_ID_KEY)).isNull();
    }

    @Test
    void aSafeIdFromTheClientIsKept() throws Exception {
        request.addHeader(REQUEST_ID_HEADER, "mobile-app-42");

        filter.doFilter(request, response, (req, res) -> { });

        assertThat(response.getHeader(REQUEST_ID_HEADER)).isEqualTo("mobile-app-42");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "two words", "x\nERROR fake log line",
            "12345678901234567890123456789012345678901234567890123456789012345"})
    void anUnsafeIdFromTheClientIsReplaced(String unsafeId) throws Exception {
        request.addHeader(REQUEST_ID_HEADER, unsafeId);

        filter.doFilter(request, response, (req, res) -> { });

        assertThat(response.getHeader(REQUEST_ID_HEADER)).isNotEqualTo(unsafeId).matches("[a-f0-9-]{36}");
    }

    @Test
    void logsTheOutcomeWithoutTheQueryString(CapturedOutput output) throws Exception {
        request.setQueryString("email=asha@example.com");

        filter.doFilter(request, response, (req, res) -> ((HttpServletResponse) res).setStatus(404));

        assertThat(output).contains("GET /api/employees/7 -> 404 in ").doesNotContain("asha@example.com");
    }

    @Test
    void theIdIsRemovedEvenWhenTheRequestFails() {
        FilterChain failing = (req, res) -> {
            throw new ServletException("failed");
        };

        assertThatThrownBy(() -> filter.doFilter(request, response, failing)).isInstanceOf(ServletException.class);
        assertThat(MDC.get(REQUEST_ID_KEY)).isNull();
    }

    @Test
    void healthChecksAreNotLogged(CapturedOutput output) throws Exception {
        request.setRequestURI("/actuator/health");

        filter.doFilter(request, response, (req, res) -> { });

        assertThat(output).doesNotContain("/actuator/health");
        assertThat(response.getHeader(REQUEST_ID_HEADER)).isNull();
    }
}
