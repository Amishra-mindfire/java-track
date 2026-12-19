package com.example.leave.repository;

import static com.example.leave.repository.TestData.employee;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import com.example.leave.dto.LeaveRequestFilter;
import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveRequest;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;
import com.example.leave.entity.Role;
import com.example.leave.security.AuthenticatedUser;

/**
 * Tests {@link LeaveRequestRepository} and the constraints of the {@code leave_requests} table.
 * Each test starts with one pending casual leave from 10 to 12 March 2027.
 */
@RepositoryTest
class LeaveRequestRepositoryTest {

    private static final List<LeaveStatus> OPEN = List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);
    private static final LocalDate YEAR_START = LocalDate.of(2027, 1, 1);
    private static final LocalDate YEAR_END = LocalDate.of(2027, 12, 31);

    @Autowired
    private LeaveRequestRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private Employee employee;
    private LeaveRequest existing;

    @BeforeEach
    void saveAPendingRequest() {
        employee = entityManager.persist(employee("asha@example.com", null));
        existing = save(LeaveType.CASUAL, "2027-03-10", "2027-03-12", 3);
    }

    @ParameterizedTest(name = "{0} to {1} overlaps: {2}")
    @CsvSource({
            "2027-03-08, 2027-03-09, false", // ends the day before
            "2027-03-08, 2027-03-10, true",  // shares the first day
            "2027-03-11, 2027-03-11, true",  // lies inside
            "2027-03-01, 2027-03-31, true",  // surrounds it
            "2027-03-12, 2027-03-15, true",  // shares the last day
            "2027-03-13, 2027-03-15, false"  // starts the day after
    })
    void detectsOverlappingPeriods(LocalDate start, LocalDate end, boolean expected) {
        assertThat(repository.existsOverlapping(employee.getId(), start, end, OPEN, null)).isEqualTo(expected);
    }

    @Test
    void overlapIgnoresOtherEmployeesOtherStatusesAndTheExcludedRequest() {
        Employee colleague = entityManager.persistAndFlush(employee("ravi@example.com", null));
        LocalDate start = existing.getStartDate();
        LocalDate end = existing.getEndDate();

        assertThat(repository.existsOverlapping(colleague.getId(), start, end, OPEN, null)).isFalse();
        assertThat(repository.existsOverlapping(employee.getId(), start, end, List.of(LeaveStatus.APPROVED), null))
                .isFalse();
        assertThat(repository.existsOverlapping(employee.getId(), start, end, OPEN, existing.getId())).isFalse();
    }

    @Test
    void addsUpOnlyTheMatchingRequests() {
        save(LeaveType.CASUAL, "2027-05-03", "2027-05-04", 2);
        save(LeaveType.SICK, "2027-06-07", "2027-06-07", 1);   // other type
        save(LeaveType.CASUAL, "2028-01-03", "2028-01-07", 5); // other year

        assertThat(sumCasual(LeaveStatus.PENDING, null)).isEqualTo(5);
        assertThat(sumCasual(LeaveStatus.PENDING, existing.getId())).isEqualTo(2);
        assertThat(sumCasual(LeaveStatus.APPROVED, null)).isZero();
    }

    @Test
    void listsOnlyWhatEachRoleMaySeeAndAppliesTheFilters() {
        Employee manager = entityManager.persist(employee("manager@example.com", null));
        Employee report = entityManager.persist(employee("report@example.com", manager));
        LeaveRequest reportLeave = repository.saveAndFlush(new LeaveRequest(report, LeaveType.SICK,
                LocalDate.parse("2027-04-05"), LocalDate.parse("2027-04-06"), 2, "Fever"));
        LeaveRequest managerLeave = repository.saveAndFlush(new LeaveRequest(manager, LeaveType.CASUAL,
                LocalDate.parse("2027-05-03"), LocalDate.parse("2027-05-03"), 1, "Errand"));
        LeaveRequestFilter none = new LeaveRequestFilter(null, null, null, null, null);

        assertThat(find(none, new AuthenticatedUser(1L, Role.ADMIN)))
                .containsExactlyInAnyOrder(existing, reportLeave, managerLeave);
        assertThat(find(none, new AuthenticatedUser(manager.getId(), Role.MANAGER)))
                .containsExactlyInAnyOrder(reportLeave, managerLeave);
        assertThat(find(none, new AuthenticatedUser(report.getId(), Role.EMPLOYEE))).containsExactly(reportLeave);
        // Asking for someone else's requests gives nothing, rather than their requests.
        assertThat(find(new LeaveRequestFilter(employee.getId(), null, null, null, null),
                new AuthenticatedUser(report.getId(), Role.EMPLOYEE))).isEmpty();

        AuthenticatedUser admin = new AuthenticatedUser(1L, Role.ADMIN);
        assertThat(find(new LeaveRequestFilter(null, null, LeaveType.SICK, null, null), admin)).containsExactly(reportLeave);
        assertThat(find(new LeaveRequestFilter(null, null, null, LocalDate.parse("2027-04-06"),
                LocalDate.parse("2027-04-30")), admin)).containsExactly(reportLeave);
    }

    private List<LeaveRequest> find(LeaveRequestFilter filter, AuthenticatedUser user) {
        return repository.findAll(LeaveRequestSpecifications.matching(filter, user));
    }

    @Test
    void theDatabaseRefusesALeaveThatEndsBeforeItStarts() {
        assertThatThrownBy(() -> save(LeaveType.CASUAL, "2027-08-10", "2027-08-09", 1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private long sumCasual(LeaveStatus status, Long excludedId) {
        return repository.sumWorkingDays(employee.getId(), LeaveType.CASUAL, status, YEAR_START, YEAR_END, excludedId);
    }

    private LeaveRequest save(LeaveType type, String start, String end, int workingDays) {
        return repository.saveAndFlush(new LeaveRequest(employee, type, LocalDate.parse(start),
                LocalDate.parse(end), workingDays, "Family function"));
    }
}
