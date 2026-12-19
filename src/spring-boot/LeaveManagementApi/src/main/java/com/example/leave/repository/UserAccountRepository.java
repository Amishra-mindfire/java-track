package com.example.leave.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.leave.entity.UserAccount;

/**
 * Reads and writes {@link UserAccount} rows.
 */
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    /**
     * Finds a login by email. {@code JOIN FETCH} loads the employee in the same query, because
     * logging in always needs their status too.
     *
     * @param email the employee's email in lower case
     * @return the login with its employee, or empty if there is none
     */
    @Query("SELECT u FROM UserAccount u JOIN FETCH u.employee e WHERE e.email = :email")
    Optional<UserAccount> findByEmail(@Param("email") String email);

    /**
     * @param employeeId whose login
     * @return the login, or empty if the employee has none
     */
    Optional<UserAccount> findByEmployeeId(Long employeeId);
}
