package com.example.leave.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * An employee's login: the password hash and the role. The login name is the employee's email, and
 * whether the login works follows from the employee's status, so neither is stored a second time.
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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /** For JPA. */
    protected UserAccount() {
    }

    /**
     * @param employee     the person who logs in
     * @param passwordHash hash of their password, never the password itself
     * @param role         what they are allowed to do
     */
    public UserAccount(Employee employee, String passwordHash, Role role) {
        this.employee = employee;
        this.passwordHash = passwordHash;
        this.role = role;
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

    /**
     * @return what the user is allowed to do
     */
    public Role getRole() {
        return role;
    }
}
