package com.example.leave.repository;

import java.time.LocalDate;

import com.example.leave.entity.Employee;

/**
 * Creates valid objects for the repository tests, so each test only spells out what it is about.
 */
final class TestData {

    private TestData() {
        // static helpers only
    }

    /**
     * @param email   unique email
     * @param manager the employee's manager, or null
     * @return a new, unsaved employee
     */
    static Employee employee(String email, Employee manager) {
        return new Employee("Asha", "Rao", email, "Engineering", "Developer", LocalDate.of(2024, 4, 1), manager);
    }
}
