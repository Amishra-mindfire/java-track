package com.example.banking.transaction.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One entry in the transaction log, as stored in the {@code transactions} table.
 * Both successful and failed attempts are recorded.
 *
 * @param transactionId system-generated ID, e.g. {@code TXN000001}
 * @param type          kind of money movement
 * @param fromAccount   account the money left, or {@code null} for deposits
 * @param toAccount     account the money went to, or {@code null} for withdrawals
 * @param amount        amount in rupees, always positive
 * @param status        whether the movement happened
 * @param remarks       reason for a failure, or {@code null} on success
 * @param createdAt     when the attempt was made
 */
public record Transaction(
        String transactionId,
        TransactionType type,
        String fromAccount,
        String toAccount,
        BigDecimal amount,
        TransactionStatus status,
        String remarks,
        LocalDateTime createdAt) {
}
