/**
 * Error handling: the {@code BankingException} hierarchy and the global exception handler.
 * <p>
 * Every business error is a subclass of {@link com.example.banking.exception.BankingException} that
 * carries its HTTP status and title. {@link com.example.banking.exception.GlobalExceptionHandler}
 * turns these, validation failures, security errors and unexpected errors into one RFC 9457
 * {@code ProblemDetail} format.
 */
package com.example.banking.exception;
