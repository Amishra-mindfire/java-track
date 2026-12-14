/**
 * Business logic (the M of MVC, with {@code model}): every bank rule and every transaction.
 * <p>
 * Each service is an interface with one implementation ({@code ...ServiceImpl}), so controllers and
 * other services depend on the contract only and unit tests can mock it. Methods are
 * {@code @Transactional}; money movements lock rows and record each attempt, see
 * {@link com.example.banking.service.TransactionServiceImpl}.
 * <p>
 * Uses: {@code repository}, {@code model}, {@code dto}, {@code exception}, {@code security},
 * {@code config} (properties), {@code logging}, {@code util}.
 */
package com.example.banking.service;
