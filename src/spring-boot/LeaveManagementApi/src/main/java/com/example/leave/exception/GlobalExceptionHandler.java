package com.example.leave.exception;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Turns every exception that leaves a controller into the same JSON format, RFC 9457 problem details:
 * <pre>
 * { "title": "Not found", "status": 404, "detail": "Employee 7 does not exist.",
 *   "instance": "/api/employees/7", "timestamp": "2026-12-17T09:30:00Z" }
 * </pre>
 * Validation errors add an {@code errors} object with one message per field.
 * <p>
 * The parent class already handles the errors Spring itself raises, such as a wrong HTTP method.
 * Everything, including those, ends in {@link #handleExceptionInternal}, so logging and the common
 * fields exist in one place only.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Handles all of the application's own exceptions, each with its own status and title.
     *
     * @param ex      the exception
     * @param request the current request
     * @return the error response
     */
    @ExceptionHandler(LeaveManagementException.class)
    public ResponseEntity<Object> handleLeaveManagementException(LeaveManagementException ex, WebRequest request) {
        return respond(ex, ex.getStatus(), ex.getTitle(), ex.getMessage(), request);
    }

    /**
     * Handles a change that the database refused because of a constraint. Services check the rules
     * first, so this is mainly for two requests at the same moment that both passed the check.
     *
     * @param ex      the exception; its message can contain the refused values, so it is not logged
     * @param request the current request
     * @return a 409 response
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> handleDataIntegrityViolation(DataIntegrityViolationException ex,
                                                               WebRequest request) {
        if (ex.getCause() instanceof ConstraintViolationException violation) {
            log.warn("Database constraint {} refused a change", violation.getConstraintName());
        }
        return respond(ex, HttpStatus.CONFLICT, "Conflict",
                "The change conflicts with existing data.", request);
    }

    /**
     * Handles a row that someone else changed or locked at the same time.
     *
     * @param ex      the exception
     * @param request the current request
     * @return a 409 response
     */
    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<Object> handleConcurrencyFailure(ConcurrencyFailureException ex, WebRequest request) {
        return respond(ex, HttpStatus.CONFLICT, "Changed by someone else",
                "The data was changed at the same time. Load it again and retry.", request);
    }

    /**
     * Handles a request without a valid token: none, expired, or not signed by this application. The
     * reason is logged but not returned, as it would help someone forging tokens.
     *
     * @param ex      why authentication failed
     * @param request the current request
     * @return a 401 response
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Object> handleAuthentication(AuthenticationException ex, WebRequest request) {
        log.info("Authentication failed: {}", ex.getMessage());
        ResponseEntity<Object> response = respond(ex, HttpStatus.UNAUTHORIZED, "Not authenticated",
                "Log in and send the token as 'Authorization: Bearer <token>'.", request);
        // Tells the client which kind of credentials the API expects.
        return ResponseEntity.status(response.getStatusCode()).header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(response.getBody());
    }

    /**
     * Handles a valid user whose role does not allow the request.
     *
     * @param ex      the refusal
     * @param request the current request
     * @return a 403 response
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        return respond(ex, HttpStatus.FORBIDDEN, "Access denied",
                "You are not allowed to do this.", request);
    }

    /**
     * Handles everything unexpected, such as a bug or an unreachable database. The client gets a
     * general message only; the details are in the log.
     *
     * @param ex      the exception
     * @param request the current request
     * @return a 500 response
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        return respond(ex, HttpStatus.INTERNAL_SERVER_ERROR, "Internal error",
                "Something went wrong. Please try again later.", request);
    }

    /** A field of a {@code @Valid} request body is invalid. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        ex.getBindingResult().getGlobalErrors()
                .forEach(error -> errors.putIfAbsent(error.getObjectName(), error.getDefaultMessage()));
        return respondInvalid(ex, errors, request);
    }

    /**
     * A constraint directly on a controller parameter failed. Spring then reports invalid body fields
     * through this exception as well, so both are put into the same format.
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
                                                                            HttpHeaders headers,
                                                                            HttpStatusCode status,
                                                                            WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        ex.getParameterValidationResults().forEach(result -> result.getResolvableErrors().forEach(error -> {
            String name = error instanceof FieldError fieldError
                    ? fieldError.getField()
                    : result.getMethodParameter().getParameterName();
            errors.putIfAbsent(name, error.getDefaultMessage());
        }));
        return respondInvalid(ex, errors, request);
    }

    /** The body is missing, is not JSON, or has a value of the wrong type. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        return respond(ex, HttpStatus.BAD_REQUEST, "Malformed request",
                "The request body is missing, is not valid JSON, or has a value of the wrong type. "
                        + "Dates must look like 2027-03-31.", request);
    }

    /** A path or query parameter has the wrong type, e.g. letters where an ID is expected. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
                                                        HttpStatusCode status, WebRequest request) {
        return respond(ex, HttpStatus.BAD_REQUEST, "Malformed request",
                "Parameter '" + ex.getPropertyName() + "' has an invalid value.", request);
    }

    /** Nothing is mapped to the address. Spring's own message would talk about static files. */
    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(NoResourceFoundException ex,
                                                                    HttpHeaders headers, HttpStatusCode status,
                                                                    WebRequest request) {
        return respond(ex, HttpStatus.NOT_FOUND, "Not found", "There is nothing at this address.", request);
    }

    /**
     * The last step for every error: logs it and adds the address and the timestamp. Client mistakes
     * are logged in one line at INFO; server errors at ERROR with the stack trace, as they need fixing.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode status, WebRequest request) {
        Object responseBody = body;
        if (responseBody == null && ex instanceof ErrorResponse errorResponse) {
            // Spring's own exceptions bring their description with them.
            responseBody = errorResponse.updateAndGetBody(getMessageSource(), LocaleContextHolder.getLocale());
        }
        String detail = null;
        if (responseBody instanceof ProblemDetail problem) {
            problem.setInstance(URI.create(((ServletWebRequest) request).getRequest().getRequestURI()));
            problem.setProperty("timestamp", Instant.now());
            detail = problem.getDetail();
        }
        if (status.is5xxServerError()) {
            log.error("Request failed unexpectedly", ex);
        } else {
            log.info("Request refused with {}: {}", status.value(), detail);
        }
        return super.handleExceptionInternal(ex, responseBody, headers, status, request);
    }

    private ResponseEntity<Object> respondInvalid(Exception ex, Map<String, String> errors, WebRequest request) {
        // Only the names are logged: the rejected values can be personal data.
        log.info("Invalid fields: {}", errors.keySet());
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Validation failed",
                "One or more fields are invalid.");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, new HttpHeaders(), HttpStatus.BAD_REQUEST, request);
    }

    private ResponseEntity<Object> respond(Exception ex, HttpStatus status, String title, String detail,
                                           WebRequest request) {
        return handleExceptionInternal(ex, problem(status, title, detail), new HttpHeaders(), status, request);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
