package com.example.banking.transaction.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.example.banking.common.logging.AuditLog;
import com.example.banking.transaction.model.Transaction;
import com.example.banking.transaction.model.TransactionStatus;
import com.example.banking.transaction.model.TransactionType;
import com.example.banking.transaction.repository.TransactionRepository;

/**
 * Writes entries to the transaction log, with the transaction propagation each kind of entry needs.
 * <ul>
 *   <li><b>Success</b> ({@code MANDATORY}): written inside the money movement's own transaction,
 *       so the log entry and the balance change are committed together, or rolled back together.</li>
 *   <li><b>Failure</b> ({@code REQUIRES_NEW}): when a rule refuses a movement, the movement's
 *       transaction is rolled back. A failure entry written in that same transaction would be
 *       rolled back too and lost. {@code REQUIRES_NEW} suspends the outer transaction, runs this
 *       insert in a new one on a second pooled connection, and commits it on its own.</li>
 * </ul>
 * Each entry is also written to the audit log ({@link AuditLog}) once its transaction commits.
 * <p>
 * This must be a separate bean: Spring applies {@code @Transactional} through a proxy around the
 * bean, and a call from one method to another inside the same class never passes through that
 * proxy, so {@code REQUIRES_NEW} would silently be ignored.
 */
@Component
public class TransactionRecorder {

    private final TransactionRepository transactionRepository;
    private final Clock clock;

    /**
     * @param transactionRepository the transaction log
     * @param clock                 source of the entry time
     */
    public TransactionRecorder(TransactionRepository transactionRepository, Clock clock) {
        this.transactionRepository = transactionRepository;
        this.clock = clock;
    }

    /**
     * Records a successful movement as part of the caller's transaction.
     *
     * @param type   kind of movement
     * @param from   account debited, or null
     * @param to     account credited, or null
     * @param amount amount moved
     * @return the stored entry
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Transaction recordSuccess(TransactionType type, String from, String to, BigDecimal amount) {
        Transaction transaction = insert(type, from, to, amount, TransactionStatus.SUCCESS, null);
        // Written only if the money movement's transaction commits.
        AuditLog.info("{} {} from={} to={} amount={} status=SUCCESS",
                type, transaction.transactionId(), from, to, amount);
        return transaction;
    }

    /**
     * Records a refused movement in its own, independent transaction, so it stays in the history
     * even though the movement's transaction is rolled back.
     *
     * @param type   kind of movement
     * @param from   account that would have been debited, or null
     * @param to     account that would have been credited, or null
     * @param amount amount attempted
     * @param reason why the movement was refused
     * @return the stored entry
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Transaction recordFailure(TransactionType type, String from, String to, BigDecimal amount, String reason) {
        Transaction transaction = insert(type, from, to, amount, TransactionStatus.FAILED, reason);
        // Written when this independent transaction commits, i.e. even though the movement rolls back.
        AuditLog.warn("{} {} from={} to={} amount={} status=FAILED reason=\"{}\"",
                type, transaction.transactionId(), from, to, amount, reason);
        return transaction;
    }

    /** Shared insert used by both public methods. */
    private Transaction insert(TransactionType type, String from, String to, BigDecimal amount,
                               TransactionStatus status, String remarks) {
        Transaction transaction = new Transaction(transactionRepository.nextTransactionId(), type, from, to,
                amount, status, remarks, LocalDateTime.now(clock));
        transactionRepository.insert(transaction);
        return transaction;
    }
}
