package com.example.banking.customer.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.example.banking.common.jdbc.SequenceIdGenerator;
import com.example.banking.customer.model.Customer;

/**
 * {@link CustomerRepository} implemented with plain SQL through {@link NamedParameterJdbcTemplate}.
 * <p>
 * {@code @Repository} registers the class as a bean and makes Spring translate JDBC
 * {@code SQLException}s into its own {@code DataAccessException} hierarchy (for example a unique
 * key violation becomes {@code DuplicateKeyException}), so callers never deal with raw SQL errors.
 */
@Repository
public class JdbcCustomerRepository implements CustomerRepository {

    private static final String SELECT_COLUMNS =
            "SELECT customer_id, full_name, email, phone, date_of_birth, created_at FROM customers";

    /** Turns one result-set row into a {@link Customer}; shared by every query below. */
    private static final RowMapper<Customer> ROW_MAPPER = (rs, rowNum) -> new Customer(
            rs.getString("customer_id"),
            rs.getString("full_name"),
            rs.getString("email"),
            rs.getString("phone"),
            rs.getObject("date_of_birth", LocalDate.class),
            rs.getObject("created_at", LocalDateTime.class));

    private final NamedParameterJdbcTemplate jdbc;
    private final SequenceIdGenerator idGenerator;

    /**
     * @param jdbc        JDBC helper that borrows connections from the pool and returns them
     * @param idGenerator source of new customer IDs
     */
    public JdbcCustomerRepository(NamedParameterJdbcTemplate jdbc, SequenceIdGenerator idGenerator) {
        this.jdbc = jdbc;
        this.idGenerator = idGenerator;
    }

    @Override
    public String nextCustomerId() {
        return idGenerator.nextId("customer_seq", "CUST", 4);
    }

    @Override
    public void insert(Customer customer) {
        // Named parameters (:email) are sent separately from the SQL text, so user input can
        // never change the statement itself: this is what prevents SQL injection.
        jdbc.update("""
                INSERT INTO customers (customer_id, full_name, email, phone, date_of_birth, created_at)
                VALUES (:customerId, :fullName, :email, :phone, :dateOfBirth, :createdAt)
                """,
                new MapSqlParameterSource()
                        .addValue("customerId", customer.customerId())
                        .addValue("fullName", customer.fullName())
                        .addValue("email", customer.email())
                        .addValue("phone", customer.phone())
                        .addValue("dateOfBirth", customer.dateOfBirth())
                        .addValue("createdAt", customer.createdAt()));
    }

    @Override
    public Optional<Customer> findById(String customerId) {
        return jdbc.query(SELECT_COLUMNS + " WHERE customer_id = :customerId",
                        Map.of("customerId", customerId), ROW_MAPPER)
                .stream().findFirst();
    }

    @Override
    public boolean existsByEmail(String email) {
        return exists("email", email);
    }

    @Override
    public boolean existsByPhone(String phone) {
        return exists("phone", phone);
    }

    @Override
    public List<Customer> findAll() {
        return jdbc.query(SELECT_COLUMNS + " ORDER BY created_at, customer_id", ROW_MAPPER);
    }

    /**
     * Shared uniqueness query for {@link #existsByEmail} and {@link #existsByPhone}.
     *
     * @param column column name; always a constant from this class, never user input
     * @param value  value to look for
     */
    private boolean exists(String column, String value) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM customers WHERE " + column + " = :value",
                Map.of("value", value), Integer.class);
        return count != null && count > 0;
    }
}
