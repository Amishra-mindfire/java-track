package com.example.leave.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.leave.entity.Employee;
import com.example.leave.entity.EmployeeStatus;

import jakarta.persistence.LockModeType;

/**
 * Reads and writes {@link Employee} rows.
 */
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    /**
     * @param email email in lower case
     * @return whether any employee, active or not, uses this email
     */
    boolean existsByEmail(String email);

    /**
     * Tells whether someone still manages people, for example before they are deactivated.
     *
     * @param managerId ID of the manager
     * @param status    which of their reports to look for
     * @return whether the manager has at least one direct report with that status
     */
    boolean existsByManagerIdAndStatus(Long managerId, EmployeeStatus status);

    /**
     * Loads an employee and locks the row ({@code SELECT ... FOR UPDATE}) until the transaction ends.
     * <p>
     * Every operation that changes someone's leave takes this lock first, so two of them for the same
     * employee run one after the other. Without it, two requests sent at the same moment could both
     * pass the overlap and balance checks before either one is saved.
     *
     * @param id employee ID
     * @return the locked employee, or empty if there is none
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Employee e WHERE e.id = :id")
    Optional<Employee> findByIdForUpdate(@Param("id") Long id);
}
