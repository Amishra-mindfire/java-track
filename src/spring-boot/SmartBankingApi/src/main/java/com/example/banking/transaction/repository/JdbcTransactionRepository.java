package com.example.banking.transaction.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.example.banking.common.jdbc.SequenceIdGenerator;
import com.example.banking.transaction.model.Transaction;
import com.example.banking.transaction.model.TransactionStatus;
import com.example.banking.transaction.model.TransactionType;

/**
 * {@link TransactionRepository} implemented with plain SQL through {@link NamedParameterJdbcTemplate}.
 */
@Repository
public class JdbcTransactionRepository implements TransactionRepository {

    /** Turns one result-set row into a {@link Transaction}. */
    private static final RowMapper<Transaction> ROW_MAPPER = (rs, rowNum) -> new Transaction(
            rs.getString("transaction_id"),
            TransactionType.valueOf(rs.getString("type")),
            rs.getString("from_account"),
            rs.getString("to_account"),
            rs.getBigDecimal("amount"),
            TransactionStatus.valueOf(rs.getString("status")),
            rs.getString("remarks"),
            rs.getObject("created_at", LocalDateTime.class));

    private final NamedParameterJdbcTemplate jdbc;
    private final SequenceIdGenerator idGenerator;

    /**
     * @param jdbc        JDBC helper that borrows connections from the pool and returns them
     * @param idGenerator source of new transaction IDs
     */
    public JdbcTransactionRepository(NamedParameterJdbcTemplate jdbc, SequenceIdGenerator idGenerator) {
        this.jdbc = jdbc;
        this.idGenerator = idGenerator;
    }

    @Override
    public String nextTransactionId() {
        return idGenerator.nextId("transaction_seq", "TXN", 6);
    }

    @Override
    public void insert(Transaction transaction) {
        jdbc.update("""
                INSERT INTO transactions (transaction_id, type, from_account, to_account, amount, status, remarks, created_at)
                VALUES (:transactionId, :type, :fromAccount, :toAccount, :amount, :status, :remarks, :createdAt)
                """,
                new MapSqlParameterSource()
                        .addValue("transactionId", transaction.transactionId())
                        .addValue("type", transaction.type().name())
                        .addValue("fromAccount", transaction.fromAccount())
                        .addValue("toAccount", transaction.toAccount())
                        .addValue("amount", transaction.amount())
                        .addValue("status", transaction.status().name())
                        .addValue("remarks", transaction.remarks())
                        .addValue("createdAt", transaction.createdAt()));
    }

    @Override
    public List<Transaction> findByAccount(String accountNumber) {
        return jdbc.query("""
                SELECT transaction_id, type, from_account, to_account, amount, status, remarks, created_at
                FROM transactions
                WHERE from_account = :accountNumber OR to_account = :accountNumber
                ORDER BY created_at DESC, transaction_id DESC
                """, Map.of("accountNumber", accountNumber), ROW_MAPPER);
    }

    @Override
    public BigDecimal sumOutgoingSince(String accountNumber, LocalDateTime since) {
        // COALESCE turns the NULL that SUM returns for zero rows into 0.
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(amount), 0) FROM transactions
                WHERE from_account = :accountNumber
                  AND status = 'SUCCESS'
                  AND type IN ('WITHDRAWAL', 'TRANSFER')
                  AND created_at >= :since
                """,
                Map.of("accountNumber", accountNumber, "since", since), BigDecimal.class);
    }
}
