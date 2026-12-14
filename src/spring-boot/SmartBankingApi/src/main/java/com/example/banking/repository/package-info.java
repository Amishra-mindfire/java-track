/**
 * Data access with plain JDBC through {@code NamedParameterJdbcTemplate}.
 * <p>
 * Each repository is an interface with a {@code Jdbc...} implementation holding the SQL and the row
 * mapping. {@link com.example.banking.repository.SequenceIdGenerator} produces the readable IDs
 * ({@code CUST0001}, {@code SB00000001}, {@code TXN000001}) from database sequences.
 * <p>
 * Uses: {@code model}.
 */
package com.example.banking.repository;
