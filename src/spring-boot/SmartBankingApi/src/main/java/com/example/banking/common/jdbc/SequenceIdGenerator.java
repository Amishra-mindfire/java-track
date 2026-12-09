package com.example.banking.common.jdbc;

import java.util.Map;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Generates readable, unique IDs such as {@code SB00000001} from database sequences.
 * <p>
 * A database sequence never hands out the same number twice, even to two requests running at
 * the same moment or after a restart, which an in-memory counter (as in the console version)
 * could not guarantee. All three repositories use this one helper instead of repeating the
 * same query-and-format code.
 */
@Component
public class SequenceIdGenerator {

    private final NamedParameterJdbcTemplate jdbc;

    /**
     * @param jdbc JDBC helper auto-configured by Spring Boot on top of the connection pool
     */
    public SequenceIdGenerator(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Takes the next value of a sequence and formats it as a prefixed, zero-padded ID.
     *
     * @param sequenceName name of the database sequence, e.g. {@code account_seq}; never user input
     * @param prefix       text in front of the number, e.g. {@code SB}
     * @param digits       width the number is zero-padded to, e.g. 8 gives {@code 00000001}
     * @return the new ID, e.g. {@code SB00000001}
     */
    public String nextId(String sequenceName, String prefix, int digits) {
        // Sequence names cannot be bind parameters in SQL, so the name is concatenated. It always
        // comes from a constant in a repository, never from a request, so there is no injection risk.
        Long value = jdbc.queryForObject("SELECT NEXT VALUE FOR " + sequenceName, Map.of(), Long.class);
        return prefix + String.format("%0" + digits + "d", value);
    }
}
