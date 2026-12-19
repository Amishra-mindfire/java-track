package com.example.leave.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.leave.dto.CreateEmployeeRequest;
import com.example.leave.dto.EmployeeFilter;
import com.example.leave.dto.EmployeeRequest;
import com.example.leave.dto.EmployeeResponse;
import com.example.leave.dto.EmployeeSummary;
import com.example.leave.dto.PageResponse;
import com.example.leave.entity.Employee;
import com.example.leave.entity.EmployeeStatus;
import com.example.leave.entity.LeaveRequest;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;
import com.example.leave.entity.Role;
import com.example.leave.entity.UserAccount;
import com.example.leave.exception.BusinessRuleException;
import com.example.leave.exception.DuplicateResourceException;
import com.example.leave.exception.ForbiddenException;
import com.example.leave.exception.ResourceNotFoundException;
import com.example.leave.mapper.EmployeeMapper;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.repository.LeaveRequestRepository;
import com.example.leave.repository.UserAccountRepository;
import com.example.leave.security.AuthenticatedUser;

/**
 * Unit tests for the rules in {@link EmployeeServiceImpl}.
 * <p>
 * {@code @Mock} replaces the repository with a fake whose answers each test decides, so no database is
 * needed; the password encoder is mocked as well. {@code @Spy} uses the real mapper, as it has no dependencies. {@code @InjectMocks} creates
 * the service and passes all of them to its constructor.
 */
@ExtendWith(MockitoExtension.class)
class EmployeeServiceImplTest {

    private static final LocalDate JOINED = LocalDate.of(2024, 4, 1);
    private static final AuthenticatedUser ADMIN = new AuthenticatedUser(99L, Role.ADMIN);

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Spy
    private EmployeeMapper employeeMapper = new EmployeeMapper();

    @InjectMocks
    private EmployeeServiceImpl service;

    // ------------------------------------------------------------------ create

    @Test
    void createSavesAnActiveEmployeeWithRoleManagerAndLogin() {
        when(employeeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(manager(1L, null)));
        when(employeeRepository.save(any())).thenAnswer(call -> withId(call.getArgument(0), 5L));
        when(passwordEncoder.encode("Welcome@2027")).thenReturn("hashed");

        EmployeeResponse created = service.create(create("new@example.com", 1L, Role.MANAGER));

        assertThat(created.id()).isEqualTo(5L);
        assertThat(created.status()).isEqualTo(EmployeeStatus.ACTIVE);
        assertThat(created.role()).isEqualTo(Role.MANAGER);
        assertThat(created.manager()).isEqualTo(new EmployeeSummary(1L, "Asha Rao"));
        ArgumentCaptor<UserAccount> account = ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).save(account.capture());
        assertThat(account.getValue().getPasswordHash()).isEqualTo("hashed");
        assertThat(account.getValue().getEmployee().getId()).isEqualTo(5L);
    }

    @Test
    void createRefusesAnEmailThatIsInUseWithoutRepeatingIt() {
        when(employeeRepository.existsByEmail("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(create("taken@example.com", null, Role.EMPLOYEE)))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageNotContaining("taken@example.com");
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void createRefusesAnUnknownManager() {
        when(employeeRepository.findByIdForUpdate(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(create("new@example.com", 9L, Role.EMPLOYEE)))
                .isInstanceOf(BusinessRuleException.class).hasMessage("Manager 9 does not exist.");
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void createRefusesAManagerWhoHasLeft() {
        Employee manager = employee(1L, null);
        manager.deactivate();
        when(employeeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(manager));

        assertThatThrownBy(() -> service.create(create("new@example.com", 1L, Role.EMPLOYEE)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("no longer works");
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void createRefusesAManagerWithoutAManagingRole() {
        when(employeeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(employee(1L, null)));

        assertThatThrownBy(() -> service.create(create("new@example.com", 1L, Role.EMPLOYEE)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("MANAGER or ADMIN role");
        verify(employeeRepository, never()).save(any());
    }

    // ------------------------------------------------------------------ get and list

    @Test
    void anEmployeeCanBeSeenByThemselvesTheirManagerAndAnAdministrator() {
        when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee(5L, manager(1L, null))));

        assertThat(service.get(5L, new AuthenticatedUser(5L, Role.EMPLOYEE)).id()).isEqualTo(5L);
        assertThat(service.get(5L, new AuthenticatedUser(1L, Role.MANAGER)).id()).isEqualTo(5L);
        assertThat(service.get(5L, ADMIN).id()).isEqualTo(5L);
    }

    @Test
    void colleaguesAndOtherManagersCannotSeeAnEmployee() {
        when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee(5L, manager(1L, null))));

        assertThatThrownBy(() -> service.get(5L, new AuthenticatedUser(6L, Role.EMPLOYEE)))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.get(5L, new AuthenticatedUser(2L, Role.MANAGER)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void aManagerCannotListAnotherManagersTeam() {
        EmployeeFilter otherTeam = new EmployeeFilter(null, null, 2L, null);

        assertThatThrownBy(() -> service.list(otherTeam, PageRequest.of(0, 20), new AuthenticatedUser(1L, Role.MANAGER)))
                .isInstanceOf(ForbiddenException.class);
        verify(employeeRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void getReturnsTheEmployeeOrFailsWithNotFound() {
        when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee(5L, null)));
        when(employeeRepository.findById(6L)).thenReturn(Optional.empty());

        assertThat(service.get(5L, ADMIN).email()).isEqualTo("employee5@example.com");
        assertThatThrownBy(() -> service.get(6L, ADMIN))
                .isInstanceOf(ResourceNotFoundException.class).hasMessage("Employee 6 does not exist.");
    }

    @Test
    void listConvertsThePage() {
        Pageable secondPage = PageRequest.of(1, 2);
        when(employeeRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(employee(5L, null)), secondPage, 3));

        PageResponse<EmployeeResponse> page = service.list(new EmployeeFilter(null, null, null, null), secondPage, ADMIN);

        assertThat(page.content()).extracting(EmployeeResponse::id).containsExactly(5L);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(2);
    }

    // ------------------------------------------------------------------ update

    @Test
    void updateChangesTheDetails() {
        Employee employee = employee(5L, employee(1L, null));
        when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));

        EmployeeResponse updated = service.update(5L, request("changed@example.com", null));

        assertThat(updated.email()).isEqualTo("changed@example.com");
        assertThat(updated.manager()).isNull();
    }

    @Test
    void updateAllowsTheEmployeeToKeepTheirOwnEmailAndManager() {
        Employee manager = employee(1L, null);
        manager.deactivate();
        when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee(5L, manager)));

        // The manager has left, but correcting a name must still be possible.
        EmployeeResponse updated = service.update(5L, request("employee5@example.com", 1L));

        assertThat(updated.manager().id()).isEqualTo(1L);
        verify(employeeRepository, never()).existsByEmail(any());
    }

    @Test
    void updateRefusesSomeoneElsesEmail() {
        Employee employee = employee(5L, null);
        when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
        when(employeeRepository.existsByEmail("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.update(5L, request("taken@example.com", null)))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(employee.getEmail()).isEqualTo("employee5@example.com");
    }

    @Test
    void updateRefusesToMakeSomeoneTheirOwnManager() {
        Employee employee = manager(5L, null);
        when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
        when(employeeRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(employee));

        assertThatThrownBy(() -> service.update(5L, request("employee5@example.com", 5L)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("cannot report to themselves");
    }

    @Test
    void updateRefusesAManagerWhoReportsToTheEmployeeThroughOthers() {
        Employee boss = employee(1L, null);
        Employee middle = employee(2L, boss);
        Employee junior = manager(3L, middle);
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(boss));
        when(employeeRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(junior));

        assertThatThrownBy(() -> service.update(1L, request("employee1@example.com", 3L)))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(boss.getManager()).isNull();
    }

    // ------------------------------------------------------------------ change role

    @Test
    void changeRolePromotesAnEmployee() {
        when(employeeRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(employee(5L, null)));

        assertThat(service.changeRole(5L, Role.MANAGER, ADMIN).role()).isEqualTo(Role.MANAGER);
    }

    @Test
    void changeRoleRefusesTheUsersOwnRole() {
        assertThatThrownBy(() -> service.changeRole(99L, Role.EMPLOYEE, ADMIN))
                .isInstanceOf(BusinessRuleException.class).hasMessage("You cannot change your own role.");
        verify(employeeRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void changeRoleRefusesToDemoteSomeoneWhoStillManagesOthers() {
        Employee manager = manager(1L, null);
        when(employeeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(manager));
        when(employeeRepository.existsByManagerIdAndStatus(1L, EmployeeStatus.ACTIVE)).thenReturn(true);

        assertThatThrownBy(() -> service.changeRole(1L, Role.EMPLOYEE, ADMIN)).isInstanceOf(BusinessRuleException.class);
        assertThat(manager.getRole()).isEqualTo(Role.MANAGER);
    }

    // ------------------------------------------------------------------ deactivate

    @Test
    void deactivateRefusesTheUserThemselves() {
        assertThatThrownBy(() -> service.deactivate(99L, ADMIN))
                .isInstanceOf(BusinessRuleException.class).hasMessage("You cannot deactivate yourself.");
    }

    @Test
    void deactivateMarksTheEmployeeAsInactive() {
        Employee employee = employee(5L, null);
        when(employeeRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(employee));

        service.deactivate(5L, ADMIN);

        assertThat(employee.getStatus()).isEqualTo(EmployeeStatus.INACTIVE);
    }

    @Test
    void deactivateCancelsPendingLeave() {
        Employee employee = employee(5L, null);
        LeaveRequest pending = new LeaveRequest(employee, LeaveType.CASUAL, JOINED.plusYears(3),
                JOINED.plusYears(3), 1, "Trip");
        when(employeeRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(employee));
        when(leaveRequestRepository.findByEmployeeIdAndStatus(5L, LeaveStatus.PENDING)).thenReturn(List.of(pending));

        service.deactivate(5L, ADMIN);

        assertThat(pending.getStatus()).isEqualTo(LeaveStatus.CANCELLED);
    }

    @Test
    void deactivateRefusesAManagerWithActiveReports() {
        Employee manager = employee(1L, null);
        when(employeeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(manager));
        when(employeeRepository.existsByManagerIdAndStatus(1L, EmployeeStatus.ACTIVE)).thenReturn(true);

        assertThatThrownBy(() -> service.deactivate(1L, ADMIN)).isInstanceOf(BusinessRuleException.class);
        assertThat(manager.isActive()).isTrue();
    }

    @Test
    void deactivateFailsForAnUnknownEmployee() {
        when(employeeRepository.findByIdForUpdate(6L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deactivate(6L, ADMIN)).isInstanceOf(ResourceNotFoundException.class);
    }

    // ------------------------------------------------------------------ helpers

    private static CreateEmployeeRequest create(String email, Long managerId, Role role) {
        return new CreateEmployeeRequest(request(email, managerId), role, "Welcome@2027");
    }

    private static EmployeeRequest request(String email, Long managerId) {
        return new EmployeeRequest("Asha", "Rao", email, "Engineering", "Developer", JOINED, managerId);
    }

    private static Employee employee(Long id, Employee manager) {
        return withId(new Employee("Asha", "Rao", "employee" + id + "@example.com", "Engineering", "Developer",
                JOINED, manager), id);
    }

    private static Employee manager(Long id, Employee manager) {
        Employee employee = employee(id, manager);
        employee.changeRole(Role.MANAGER);
        return employee;
    }

    /** Sets the ID, which only the database does outside of tests and which therefore has no setter. */
    private static Employee withId(Employee employee, Long id) {
        ReflectionTestUtils.setField(employee, "id", id);
        return employee;
    }
}
