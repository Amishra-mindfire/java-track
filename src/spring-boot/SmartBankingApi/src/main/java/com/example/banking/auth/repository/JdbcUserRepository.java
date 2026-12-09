package com.example.banking.auth.repository;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.example.banking.auth.model.AppUser;
import com.example.banking.common.security.Role;

/**
 * {@link UserRepository} implemented with plain SQL through {@link NamedParameterJdbcTemplate}.
 */
@Repository
public class JdbcUserRepository implements UserRepository {

    private static final RowMapper<AppUser> ROW_MAPPER = (rs, rowNum) -> new AppUser(
            rs.getString("username"),
            rs.getString("password_hash"),
            Role.valueOf(rs.getString("role")),
            rs.getString("customer_id"),
            rs.getObject("created_at", LocalDateTime.class));

    private final NamedParameterJdbcTemplate jdbc;

    /**
     * @param jdbc JDBC helper that borrows connections from the pool and returns them
     */
    public JdbcUserRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insert(AppUser user) {
        jdbc.update("""
                INSERT INTO app_users (username, password_hash, role, customer_id, created_at)
                VALUES (:username, :passwordHash, :role, :customerId, :createdAt)
                """,
                new MapSqlParameterSource()
                        .addValue("username", user.username())
                        .addValue("passwordHash", user.passwordHash())
                        .addValue("role", user.role().name())
                        .addValue("customerId", user.customerId())
                        .addValue("createdAt", user.createdAt()));
    }

    @Override
    public Optional<AppUser> findByUsername(String username) {
        return jdbc.query("""
                SELECT username, password_hash, role, customer_id, created_at
                FROM app_users WHERE username = :username
                """, Map.of("username", username), ROW_MAPPER).stream().findFirst();
    }

    @Override
    public boolean existsByUsername(String username) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM app_users WHERE username = :username",
                Map.of("username", username), Integer.class);
        return count != null && count > 0;
    }
}
