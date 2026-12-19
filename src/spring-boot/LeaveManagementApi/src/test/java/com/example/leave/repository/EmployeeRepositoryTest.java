package com.example.leave.repository;

import static com.example.leave.repository.TestData.employee;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.example.leave.dto.EmployeeFilter;
import com.example.leave.entity.Employee;
import com.example.leave.entity.EmployeeStatus;
import com.example.leave.entity.Role;

import jakarta.persistence.LockModeType;

/**
 * Tests {@link EmployeeRepository} and the constraints of the {@code employees} table.
 */
@RepositoryTest
@ExtendWith(OutputCaptureExtension.class)
class EmployeeRepositoryTest {

    private static final LocalDate JOINED = LocalDate.of(2024, 4, 1);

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
        assertThat(found.getRole()).isEqualTo(Role.EMPLOYEE);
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
    void filtersCanBeCombined() {
        Employee manager = repository.save(new Employee("Meera", "Iyer", "meera@example.com", "Engineering",
                "Lead", JOINED, null));
        Employee asha = repository.save(new Employee("Asha", "Rao", "asha_rao@example.com", "Engineering",
                "Developer", JOINED, manager));
        Employee ravi = repository.save(new Employee("Ravi", "Das", "ravi@example.com", "Sales",
                "Analyst", JOINED, manager));
        ravi.deactivate();

        assertThat(find(new EmployeeFilter(null, null, null, null))).containsExactlyInAnyOrder(manager, asha, ravi);
        assertThat(find(new EmployeeFilter("Engineering", null, null, null))).containsExactlyInAnyOrder(manager, asha);
        assertThat(find(new EmployeeFilter(null, EmployeeStatus.INACTIVE, null, null))).containsExactly(ravi);
        assertThat(find(new EmployeeFilter(null, EmployeeStatus.ACTIVE, manager.getId(), null))).containsExactly(asha);
        assertThat(find(new EmployeeFilter(null, null, null, "ASHA RA"))).containsExactly(asha);
        assertThat(find(new EmployeeFilter(null, null, null, "ravi@"))).containsExactly(ravi);
        // _ and % are searched for literally and do not match everything.
        assertThat(find(new EmployeeFilter(null, null, null, "_"))).containsExactly(asha);
        assertThat(find(new EmployeeFilter(null, null, null, "%"))).isEmpty();
    }

    @Test
    void aPageIsSortedAndAlreadyContainsTheManagers() {
        Employee manager = repository.save(employee("manager@example.com", null));
        repository.save(employee("b@example.com", manager));
        repository.save(employee("a@example.com", manager));
        entityManager.flush();
        entityManager.clear();

        Page<Employee> page = repository.findAll(
                EmployeeSpecifications.matching(new EmployeeFilter(null, null, manager.getId(), null)),
                PageRequest.of(0, 1, Sort.by("email")));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Employee::getEmail).containsExactly("a@example.com");
        assertThat(Hibernate.isInitialized(page.getContent().get(0).getManager())).isTrue();
    }

    private List<Employee> find(EmployeeFilter filter) {
        return repository.findAll(EmployeeSpecifications.matching(filter));
    }

    @Test
    void findByIdForUpdateLocksTheRow() {
        Long id = repository.saveAndFlush(employee("asha@example.com", null)).getId();
        entityManager.clear();

        Employee locked = repository.findByIdForUpdate(id).orElseThrow();

        assertThat(entityManager.getEntityManager().getLockMode(locked)).isEqualTo(LockModeType.PESSIMISTIC_WRITE);
    }
}
