package com.example.banking.common.exception;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Turns every exception that leaves a controller into an RFC 9457 {@link ProblemDetail} response,
 * so clients always get the same JSON error shape:
 * <pre>
 * { "type": "about:blank", "title": "Minimum balance required", "status": 422,
 *   "detail": "A minimum balance of ₹2,000.00 must be kept ...", "instance": "/api/accounts/SB00000001/withdraw",
 *   "timestamp": "...", "errors": { "amount": "..." } }   // errors only for validation failures
 * </pre>
 * <p>
 * {@code @RestControllerAdvice} applies the handlers to all controllers. Extending
 * {@link ResponseEntityExceptionHandler} gives ready-made handling for Spring MVC's own errors
 * (unsupported media type, wrong HTTP method, ...); the overrides below improve the messages for
 * the validation and unreadable-body cases.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Handles every business-rule failure. Each {@link BankingException} carries its own status and
     * title, so this one method covers all of them.
     *
     * @param ex      the business exception
     * @param request the current request, used for the {@code instance} field
     * @return a problem response with the exception's status
     */
    @ExceptionHandler(BankingException.class)
    public ResponseEntity<ProblemDetail> handleBankingException(BankingException ex, HttpServletRequest request) {
        log.warn("Business rule refused {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        ProblemDetail problem = problem(ex.getStatus(), ex.getTitle(), ex.getMessage(), request.getRequestURI());
        return ResponseEntity.status(ex.getStatus()).body(problem);
    }

    /**
     * No token, or an invalid or expired one. Reached from the security filter through
     * {@code ProblemDetailSecurityHandler}.
     *
     * @param ex      why authentication failed (logged, not shown: it may describe the token)
     * @param request the current request
     * @return a 401 problem response
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        log.warn("Authentication failed for {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        ProblemDetail problem = problem(HttpStatus.UNAUTHORIZED, "Not authenticated",
                "A valid access token is required. Log in and send it as 'Authorization: Bearer <token>'.",
                request.getRequestURI());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
    }

    /**
     * A logged-in user lacks the role an endpoint needs, e.g. a customer calling a staff-only
     * endpoint protected by {@code @PreAuthorize}.
     *
     * @param ex      the denial
     * @param request the current request
     * @return a 403 problem response
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Access denied for {} {}", request.getMethod(), request.getRequestURI());
        ProblemDetail problem = problem(HttpStatus.FORBIDDEN, "Access denied",
                "You do not have permission to perform this action.", request.getRequestURI());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }

    /**
     * Last-resort handler for anything unexpected (a bug, the database being down, ...). The client
     * gets a generic message; the full stack trace goes only to the log, so internals never leak.
     *
     * @param ex      the unexpected exception
     * @param request the current request
     * @return a 500 problem response
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        ProblemDetail problem = problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal error",
                "Something went wrong on our side. Please try again later.", request.getRequestURI());
        return ResponseEntity.internalServerError().body(problem);
    }

    /**
     * A {@code @Valid @RequestBody} failed: returns every field error, e.g.
     * {@code "errors": {"email": "Email must be a valid email address"}}.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return validationProblem(errors, request);
    }

    /**
     * Method validation failed. Spring uses method validation instead of plain {@code @Valid} when
     * a controller method has a constraint directly on a parameter (such as {@code @AccountNumber}
     * on a path variable); body field errors then arrive here too. Field errors are keyed by field
     * name and parameter errors by parameter name, so the response shape is the same either way.
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
                                                                            HttpHeaders headers,
                                                                            HttpStatusCode status,
                                                                            WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> result.getResolvableErrors().forEach(error -> {
            String key = error instanceof FieldError fieldError
                    ? fieldError.getField()
                    : result.getMethodParameter().getParameterName();
            errors.putIfAbsent(key, error.getDefaultMessage());
        }));
        return validationProblem(errors, request);
    }

    /**
     * The body is missing, is not valid JSON, or has a value of the wrong type (such as
     * {@code "amount": "abc"} or an unknown account type).
     */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Malformed request",
                "The request body is missing or is not valid JSON with the expected field types. "
                        + "Dates use yyyy-MM-dd, amounts are numbers and accountType is SAVINGS or CURRENT.",
                path(request));
        return ResponseEntity.badRequest().body(problem);
    }

    /** Shared response for both kinds of validation failure. */
    private ResponseEntity<Object> validationProblem(Map<String, String> errors, WebRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Validation failed",
                "One or more fields are invalid.", path(request));
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(problem);
    }

    /** Builds the common problem shape used by every handler in this class. */
    private static ProblemDetail problem(HttpStatusCode status, String title, String detail, String path) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(path));
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }

    /** Extracts the request path from Spring's {@link WebRequest} description ("uri=/api/..."). */
    private static String path(WebRequest request) {
        return request.getDescription(false).replace("uri=", "");
    }
}
