package com.example.leave.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * An employee's login. It holds only the password hash: the login name is the employee's email, the
 * role is on the employee, and whether the login works follows from the employee's status. Nothing
 * is stored twice.
 */
@Entity
@Table(name = "user_accounts")
public class UserAccount extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, unique = true)
    private Employee employee;

    /** One-way hash; the password itself is never stored. */
    @Column(nullable = false, length = 100)
    private String passwordHash;

    /** For JPA. */
    protected UserAccount() {
    }

    /**
     * @param employee     the person who logs in
     * @param passwordHash hash of their password, never the password itself
     */
    public UserAccount(Employee employee, String passwordHash) {
        this.employee = employee;
        this.passwordHash = passwordHash;
    }

    /**
     * @param passwordHash hash of the new password
     */
    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /**
     * @return the person who logs in
     */
    public Employee getEmployee() {
        return employee;
    }

    /**
     * @return the password hash
     */
    public String getPasswordHash() {
        return passwordHash;
    }
}
