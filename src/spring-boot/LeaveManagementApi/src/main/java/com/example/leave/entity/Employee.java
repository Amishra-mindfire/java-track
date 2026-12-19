package com.example.leave.entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A person working for the company.
 * <p>
 * The manager is also an employee, so the table refers to itself. Login data is in
 * {@link UserAccount}, which keeps password hashes out of everything that only needs the profile.
 * The role is here rather than there, because lists of employees show it.
 */
@Entity
@Table(name = "employees")
public class Employee extends BaseEntity {

    @Column(nullable = false, length = 50)
    private String firstName;

    @Column(nullable = false, length = 50)
    private String lastName;

    /** Unique, stored in lower case, and also the login name. */
    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 50)
    private String department;

    @Column(nullable = false, length = 100)
    private String designation;

    @Column(nullable = false)
    private LocalDate joiningDate;

    /** Stored by name, not by position, so adding or reordering constants cannot corrupt old rows. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EmployeeStatus status;

    /** What the employee is allowed to do in the application. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /**
     * Who approves this employee's leave, or null if an admin does. {@code LAZY} loads the manager
     * only when used; otherwise each employee would pull in their whole chain of managers.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id")
    private Employee manager;

    /** For JPA, which creates the object first and then fills in its fields. */
    protected Employee() {
    }

    /**
     * Creates a new, active employee with the role {@link Role#EMPLOYEE}.
     *
     * @param firstName   first name
     * @param lastName    last name
     * @param email       unique email in lower case
     * @param department  department name
     * @param designation job title
     * @param joiningDate first working day
     * @param manager     who approves their leave, or null if an admin does
     */
    public Employee(String firstName, String lastName, String email, String department, String designation,
                    LocalDate joiningDate, Employee manager) {
        update(firstName, lastName, email, department, designation, joiningDate, manager);
        this.status = EmployeeStatus.ACTIVE;
        this.role = Role.EMPLOYEE;
    }

    /**
     * Replaces all details except the status. There is one method instead of a setter per field, so an
     * employee never exists with only half of a change. It is final because the constructor calls it.
     *
     * @param firstName   first name
     * @param lastName    last name
     * @param email       unique email in lower case
     * @param department  department name
     * @param designation job title
     * @param joiningDate first working day
     * @param manager     who approves their leave, or null if an admin does
     */
    public final void update(String firstName, String lastName, String email, String department,
                             String designation, LocalDate joiningDate, Employee manager) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.department = department;
        this.designation = designation;
        this.joiningDate = joiningDate;
        this.manager = manager;
    }

    /**
     * @param role what the employee is allowed to do from now on
     */
    public void changeRole(Role role) {
        this.role = role;
    }

    /**
     * Marks the employee as having left the company.
     */
    public void deactivate() {
        this.status = EmployeeStatus.INACTIVE;
    }

    /**
     * @return whether the person still works for the company
     */
    public boolean isActive() {
        return status == EmployeeStatus.ACTIVE;
    }

    /**
     * @return whether the role allows approving other people's leave
     */
    public boolean canManage() {
        return role == Role.MANAGER || role == Role.ADMIN;
    }

    /**
     * @return first and last name
     */
    public String getFullName() {
        return firstName + " " + lastName;
    }

    /**
     * @return first name
     */
    public String getFirstName() {
        return firstName;
    }

    /**
     * @return last name
     */
    public String getLastName() {
        return lastName;
    }

    /**
     * @return unique email in lower case, also the login name
     */
    public String getEmail() {
        return email;
    }

    /**
     * @return department name
     */
    public String getDepartment() {
        return department;
    }

    /**
     * @return job title
     */
    public String getDesignation() {
        return designation;
    }

    /**
     * @return first working day
     */
    public LocalDate getJoiningDate() {
        return joiningDate;
    }

    /**
     * @return the employment status
     */
    public EmployeeStatus getStatus() {
        return status;
    }

    /**
     * @return what the employee is allowed to do
     */
    public Role getRole() {
        return role;
    }

    /**
     * @return who approves this employee's leave, or null if an admin does
     */
    public Employee getManager() {
        return manager;
    }
}
