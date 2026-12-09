package com.example.banking.transaction.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.example.banking.transaction.model.Transaction;
import com.example.banking.transaction.model.TransactionStatus;
import com.example.banking.transaction.model.TransactionType;

/**
 * A transaction log entry returned by the API.
 *
 * @param transactionId system-generated ID
 * @param type          kind of money movement
 * @param fromAccount   account debited, or null
 * @param toAccount     account credited, or null
 * @param amount        amount moved
 * @param status        SUCCESS or FAILED
 * @param remarks       failure reason, or null
 * @param createdAt     when it happened
 */
public record TransactionResponse(
        String transactionId,
        TransactionType type,
        String fromAccount,
        String toAccount,
        BigDecimal amount,
        TransactionStatus status,
        String remarks,
        LocalDateTime createdAt) {

    /**
     * @param transaction the stored entry
     * @return its API representation
     */
    public static TransactionResponse from(Transaction transaction) {
        return new TransactionResponse(transaction.transactionId(), transaction.type(),
                transaction.fromAccount(), transaction.toAccount(), transaction.amount(),
                transaction.status(), transaction.remarks(), transaction.createdAt());
    }
}
