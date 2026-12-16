package com.example.leave.repository;

import static com.example.leave.repository.TestData.employee;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.example.leave.entity.Employee;
import com.example.leave.entity.EmployeeStatus;

import jakarta.persistence.LockModeType;

/**
 * Tests {@link EmployeeRepository} and the constraints of the {@code employees} table.
 */
@RepositoryTest
@ExtendWith(OutputCaptureExtension.class)
class EmployeeRepositoryTest {

    @Autowired
    private EmployeeRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void savesAnEmployeeWithManagerAndAuditColumns() {
        Employee manager = repository.save(employee("manager@example.com", null));
        Long id = repository.save(employee("asha@example.com", manager)).getId();
        entityManager.flush();
        // Forget the saved objects, so that the next line really reads from the database.
        entityManager.clear();

        Employee found = repository.findById(id).orElseThrow();

        assertThat(found.getEmail()).isEqualTo("asha@example.com");
        assertThat(found.getStatus()).isEqualTo(EmployeeStatus.ACTIVE);
        assertThat(found.getManager().getId()).isEqualTo(manager.getId());
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
        assertThat(found.getVersion()).isZero();
    }

    @Test
    void twoEmployeesCannotShareAnEmail(CapturedOutput output) {
        repository.saveAndFlush(employee("asha@example.com", null));

        assertThat(repository.existsByEmail("asha@example.com")).isTrue();
        assertThat(repository.existsByEmail("other@example.com")).isFalse();
        assertThatThrownBy(() -> repository.saveAndFlush(employee("asha@example.com", null)))
                .isInstanceOf(DataIntegrityViolationException.class);
        // Hibernate would otherwise write the refused address to the log.
        assertThat(output).doesNotContain("asha@example.com");
    }

    @Test
    void findsWhetherSomeoneHasActiveReports() {
        Employee manager = repository.save(employee("manager@example.com", null));
        Employee report = repository.save(employee("asha@example.com", manager));

        assertThat(repository.existsByManagerIdAndStatus(manager.getId(), EmployeeStatus.ACTIVE)).isTrue();
        assertThat(repository.existsByManagerIdAndStatus(manager.getId(), EmployeeStatus.INACTIVE)).isFalse();
        assertThat(repository.existsByManagerIdAndStatus(report.getId(), EmployeeStatus.ACTIVE)).isFalse();
    }

    @Test
    void findByIdForUpdateLocksTheRow() {
        Long id = repository.saveAndFlush(employee("asha@example.com", null)).getId();
        entityManager.clear();

        Employee locked = repository.findByIdForUpdate(id).orElseThrow();

        assertThat(entityManager.getEntityManager().getLockMode(locked)).isEqualTo(LockModeType.PESSIMISTIC_WRITE);
    }
}
