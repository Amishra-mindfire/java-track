package com.example.tasks.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns exceptions thrown by any controller into error responses.
 * <p>
 * {@code @RestControllerAdvice} applies the {@code @ExceptionHandler} methods below to every
 * controller and writes their return values as the response body. Returning a {@link ProblemDetail}
 * produces the standard RFC 9457 error format with content type {@code application/problem+json},
 * and Spring takes the HTTP status from it.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Creates the handler. Spring calls this once at startup to create the singleton bean.
     */
    public GlobalExceptionHandler() {
    }

    /**
     * Handles a request for a task that doesn't exist.
     *
     * @param ex the exception thrown by the service
     * @return a 404 problem response
     */
    @ExceptionHandler(TaskNotFoundException.class)
    public ProblemDetail handleTaskNotFound(TaskNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Task not found");
        return problem;
    }

    /**
     * Handles a request body that failed {@code @Valid} checks.
     *
     * @param ex the exception Spring throws when validation fails, holding every field error
     * @return a 400 problem response with an {@code errors} map of field name to message
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.put(error.getField(), error.getDefaultMessage());
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
        problem.setTitle("Invalid task");
        problem.setProperty("errors", errors);
        return problem;
    }

    /**
     * Handles a create request that would exceed the open-task limit.
     *
     * @param ex the exception thrown by the service
     * @return a 409 problem response
     */
    @ExceptionHandler(TaskLimitExceededException.class)
    public ProblemDetail handleTaskLimitExceeded(TaskLimitExceededException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Task limit reached");
        return problem;
    }

    /**
     * Handles validation failures on method parameters, such as elements of a {@code List<@Valid Task>}
     * request body, which Spring reports separately from a single {@code @Valid} body.
     *
     * @param ex the exception holding every failed constraint
     * @return a 400 problem response with an {@code errors} list of messages
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail handleMethodValidation(HandlerMethodValidationException ex) {
        List<String> errors = ex.getAllErrors().stream()
                .map(error -> error instanceof FieldError fieldError
                        ? fieldError.getField() + ": " + fieldError.getDefaultMessage()
                        : error.getDefaultMessage())
                .toList();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
        problem.setTitle("Invalid task");
        problem.setProperty("errors", errors);
        return problem;
    }
}
