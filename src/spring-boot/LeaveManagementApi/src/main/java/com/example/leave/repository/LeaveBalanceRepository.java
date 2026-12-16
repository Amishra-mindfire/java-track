package com.example.leave.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.leave.entity.LeaveBalance;
import com.example.leave.entity.LeaveType;

/**
 * Reads and writes {@link LeaveBalance} rows.
 */
public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {

    /**
     * @param employeeId whose balances
     * @param leaveYear  calendar year
     * @return that year's balances, one per leave type, in alphabetical order of the type
     */
    List<LeaveBalance> findByEmployeeIdAndLeaveYearOrderByLeaveType(Long employeeId, int leaveYear);

    /**
     * @param employeeId whose balance
     * @param leaveType  kind of leave
     * @param leaveYear  calendar year
     * @return the balance, or empty if none has been created for that year
     */
    Optional<LeaveBalance> findByEmployeeIdAndLeaveTypeAndLeaveYear(Long employeeId, LeaveType leaveType,
                                                                    int leaveYear);
}
