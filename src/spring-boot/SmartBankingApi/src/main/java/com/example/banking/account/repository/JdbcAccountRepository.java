package com.example.banking.account.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.example.banking.account.model.Account;
import com.example.banking.account.model.AccountStatus;
import com.example.banking.account.model.AccountType;
import com.example.banking.common.jdbc.SequenceIdGenerator;

/**
 * {@link AccountRepository} implemented with plain SQL through {@link NamedParameterJdbcTemplate}.
 */
@Repository
public class JdbcAccountRepository implements AccountRepository {

    private static final String SELECT_COLUMNS = """
            SELECT account_number, customer_id, account_type, balance, status, created_at, updated_at
            FROM accounts""";

    /** Turns one result-set row into an {@link Account}; shared by every query below. */
    private static final RowMapper<Account> ROW_MAPPER = (rs, rowNum) -> new Account(
            rs.getString("account_number"),
            rs.getString("customer_id"),
            AccountType.valueOf(rs.getString("account_type")),
            rs.getBigDecimal("balance"),
            AccountStatus.valueOf(rs.getString("status")),
            rs.getObject("created_at", LocalDateTime.class),
            rs.getObject("updated_at", LocalDateTime.class));

    private final NamedParameterJdbcTemplate jdbc;
    private final SequenceIdGenerator idGenerator;

    /**
     * @param jdbc        JDBC helper that borrows connections from the pool and returns them
     * @param idGenerator source of new account numbers
     */
    public JdbcAccountRepository(NamedParameterJdbcTemplate jdbc, SequenceIdGenerator idGenerator) {
        this.jdbc = jdbc;
        this.idGenerator = idGenerator;
    }

    @Override
    public String nextAccountNumber() {
        return idGenerator.nextId("account_seq", "SB", 8);
    }

    @Override
    public void insert(Account account) {
        jdbc.update("""
                INSERT INTO accounts (account_number, customer_id, account_type, balance, status, created_at, updated_at)
                VALUES (:accountNumber, :customerId, :accountType, :balance, :status, :createdAt, :updatedAt)
                """,
                new MapSqlParameterSource()
                        .addValue("accountNumber", account.accountNumber())
                        .addValue("customerId", account.customerId())
                        .addValue("accountType", account.accountType().name())
                        .addValue("balance", account.balance())
                        .addValue("status", account.status().name())
                        .addValue("createdAt", account.createdAt())
                        .addValue("updatedAt", account.updatedAt()));
    }

    @Override
    public Optional<Account> findByNumber(String accountNumber) {
        return queryOne(SELECT_COLUMNS + " WHERE account_number = :accountNumber", accountNumber);
    }

    @Override
    public Optional<Account> findByNumberForUpdate(String accountNumber) {
        // FOR UPDATE takes a row lock held until COMMIT or ROLLBACK; concurrent writers wait here.
        return queryOne(SELECT_COLUMNS + " WHERE account_number = :accountNumber FOR UPDATE", accountNumber);
    }

    @Override
    public List<Account> findByCustomerId(String customerId) {
        return jdbc.query(SELECT_COLUMNS + " WHERE customer_id = :customerId ORDER BY created_at, account_number",
                Map.of("customerId", customerId), ROW_MAPPER);
    }

    @Override
    public int countOpenAccounts(String customerId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM accounts WHERE customer_id = :customerId AND status <> 'CLOSED'",
                Map.of("customerId", customerId), Integer.class);
        return count == null ? 0 : count;
    }

    @Override
    public void updateBalance(String accountNumber, BigDecimal newBalance) {
        update("UPDATE accounts SET balance = :balance, updated_at = :now WHERE account_number = :accountNumber",
                new MapSqlParameterSource()
                        .addValue("accountNumber", accountNumber)
                        .addValue("balance", newBalance));
    }

    @Override
    public void updateBalanceAndStatus(String accountNumber, BigDecimal newBalance, AccountStatus newStatus) {
        update("""
                UPDATE accounts SET balance = :balance, status = :status, updated_at = :now
                WHERE account_number = :accountNumber""",
                new MapSqlParameterSource()
                        .addValue("accountNumber", accountNumber)
                        .addValue("balance", newBalance)
                        .addValue("status", newStatus.name()));
    }

    @Override
    public void updateStatus(String accountNumber, AccountStatus newStatus) {
        update("UPDATE accounts SET status = :status, updated_at = :now WHERE account_number = :accountNumber",
                new MapSqlParameterSource()
                        .addValue("accountNumber", accountNumber)
                        .addValue("status", newStatus.name()));
    }

    /** Shared single-row query used by both lookups by account number. */
    private Optional<Account> queryOne(String sql, String accountNumber) {
        return jdbc.query(sql, Map.of("accountNumber", accountNumber), ROW_MAPPER).stream().findFirst();
    }

    /**
     * Shared update helper: sets {@code :now}, runs the statement and checks that exactly one row
     * changed, so an update of a missing account fails loudly instead of silently doing nothing.
     */
    private void update(String sql, MapSqlParameterSource params) {
        int rows = jdbc.update(sql, params.addValue("now", LocalDateTime.now()));
        if (rows != 1) {
            throw new IllegalStateException("Expected to update 1 account row but updated " + rows);
        }
    }
}
