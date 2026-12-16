package com.example.leave.repository;

import static com.example.leave.repository.TestData.employee;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import com.example.leave.entity.Employee;
import com.example.leave.entity.Role;
import com.example.leave.entity.UserAccount;

/**
 * Tests {@link UserAccountRepository} and the constraints of the {@code user_accounts} table.
 */
@RepositoryTest
class UserAccountRepositoryTest {

    @Autowired
    private UserAccountRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private Employee employee;

    @BeforeEach
    void saveAnEmployeeWithALogin() {
        employee = entityManager.persist(employee("asha@example.com", null));
        repository.saveAndFlush(new UserAccount(employee, "hash", Role.EMPLOYEE));
    }

    @Test
    void findsALoginByTheEmployeesEmail() {
        entityManager.clear();

        UserAccount found = repository.findByEmail("asha@example.com").orElseThrow();

        assertThat(found.getRole()).isEqualTo(Role.EMPLOYEE);
        // Already loaded by JOIN FETCH, so reading the employee needs no second query.
        assertThat(Hibernate.isInitialized(found.getEmployee())).isTrue();
        assertThat(repository.findByEmail("nobody@example.com")).isEmpty();
    }

    @Test
    void anEmployeeCannotHaveTwoLogins() {
        assertThatThrownBy(() -> repository.saveAndFlush(new UserAccount(employee, "hash", Role.ADMIN)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
