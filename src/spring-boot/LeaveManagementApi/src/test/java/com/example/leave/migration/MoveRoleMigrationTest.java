package com.example.leave.migration;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Tests that migration V2 keeps the roles of logins that existed before it ran. The other tests start
 * with empty tables, where the copying part of the migration has nothing to do.
 */
class MoveRoleMigrationTest {

    @Test
    void existingRolesAreMovedToTheEmployees() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:migration;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        flyway(dataSource, "1").migrate();
        jdbc.update("""
                INSERT INTO employees (id, first_name, last_name, email, department, designation, joining_date,
                                       status, created_at, updated_at, version)
                VALUES (1, 'Meera', 'Iyer', 'meera@example.com', 'Engineering', 'Lead', '2024-04-01', 'ACTIVE',
                        NOW(), NOW(), 0),
                       (2, 'Asha', 'Rao', 'asha@example.com', 'Engineering', 'Developer', '2024-04-01', 'ACTIVE',
                        NOW(), NOW(), 0)""");
        jdbc.update("""
                INSERT INTO user_accounts (employee_id, password_hash, role, created_at, updated_at, version)
                VALUES (1, 'hash', 'MANAGER', NOW(), NOW(), 0)""");

        flyway(dataSource, "2").migrate();

        assertThat(jdbc.queryForList("SELECT role FROM employees ORDER BY id", String.class))
                .containsExactly("MANAGER", "EMPLOYEE");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_name = 'user_accounts' AND column_name = 'role'""", Integer.class)).isZero();
    }

    private static Flyway flyway(DriverManagerDataSource dataSource, String target) {
        return Flyway.configure().dataSource(dataSource).target(target).load();
    }
}
