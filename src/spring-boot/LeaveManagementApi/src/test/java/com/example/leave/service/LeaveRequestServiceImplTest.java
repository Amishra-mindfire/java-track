package com.example.leave.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.leave.dto.LeaveRequestRequest;
import com.example.leave.dto.LeaveRequestResponse;
import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveRequest;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;
import com.example.leave.entity.Role;
import com.example.leave.event.LeaveDecidedEvent;
import com.example.leave.exception.BusinessRuleException;
import com.example.leave.exception.ConflictException;
import com.example.leave.exception.ForbiddenException;
import com.example.leave.mapper.EmployeeMapper;
import com.example.leave.mapper.LeaveRequestMapper;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.repository.LeaveRequestRepository;
import com.example.leave.security.AuthenticatedUser;

/**
 * Unit tests for the rules of applying for, changing and deleting leave in {@link LeaveRequestServiceImpl}.
 * Today is Monday 1 March 2027 in every test.
 */
@ExtendWith(MockitoExtension.class)
class LeaveRequestServiceImplTest {

    private static final AuthenticatedUser ASHA = new AuthenticatedUser(5L, Role.EMPLOYEE);
    private static final LocalDate MONDAY = LocalDate.of(2027, 3, 8);
    private static final LocalDate FRIDAY = LocalDate.of(2027, 3, 12);

    @Mock
    private LeaveRequestRepository requestRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private LeaveBalanceService balanceService;

    @Mock
    private ApplicationEventPublisher events;

    @Spy
    private LeaveRequestMapper mapper = new LeaveRequestMapper(new EmployeeMapper());

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2027-03-01T06:00:00Z"), ZoneId.of("Asia/Kolkata"));

    @InjectMocks
    private LeaveRequestServiceImpl service;

    private Employee asha;

    @BeforeEach
    void ashaHasTenDaysAvailable() {
        asha = withId(new Employee("Asha", "Rao", "asha@example.com", "Engineering", "Developer",
                LocalDate.of(2024, 4, 1), null), 5L);
        lenient().when(employeeRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(asha));
        lenient().when(balanceService.availableDays(eq(asha), any(), anyInt(), any())).thenReturn(10);
    }

    // ------------------------------------------------------------------ apply

    @Test
    void applyingSavesAPendingRequestWithTheWorkingDays() {
        when(requestRepository.save(any())).thenAnswer(call -> withId(call.getArgument(0), 30L));

        LeaveRequestResponse created = service.apply(request(MONDAY, FRIDAY.plusDays(3)), ASHA);

        assertThat(created.id()).isEqualTo(30L);
        assertThat(created.status()).isEqualTo(LeaveStatus.PENDING);
        assertThat(created.workingDays()).isEqualTo(6);
        assertThat(created.employee().name()).isEqualTo("Asha Rao");
        // The lock is taken before anything is checked.
        verify(employeeRepository).findByIdForUpdate(5L);
    }

    @Test
    void leaveCannotStartInThePastButTodayIsFine() {
        when(requestRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        assertThatThrownBy(() -> service.apply(request(LocalDate.of(2027, 2, 26), MONDAY), ASHA))
                .isInstanceOf(BusinessRuleException.class).hasMessage("Leave cannot start in the past.");
        assertThat(service.apply(request(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 1)), ASHA).workingDays())
                .isEqualTo(1);
    }

    @Test
    void leaveCannotSpanTwoYears() {
        assertThatThrownBy(() -> service.apply(request(LocalDate.of(2027, 12, 30), LocalDate.of(2028, 1, 4)), ASHA))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("two years");
    }

    @Test
    void aWeekendAloneIsNotLeave() {
        assertThatThrownBy(() -> service.apply(request(LocalDate.of(2027, 3, 6), LocalDate.of(2027, 3, 7)), ASHA))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("only a weekend");
    }

    @Test
    void overlappingLeaveIsAConflict() {
        when(requestRepository.existsOverlapping(5L, MONDAY, FRIDAY, LeaveRequestServiceImpl.ACTIVE_STATUSES, null))
                .thenReturn(true);

        assertThatThrownBy(() -> service.apply(request(MONDAY, FRIDAY), ASHA)).isInstanceOf(ConflictException.class);
        verify(requestRepository, never()).save(any());
    }

    @Test
    void moreDaysThanAvailableAreRefused() {
        when(balanceService.availableDays(asha, LeaveType.CASUAL, 2027, null)).thenReturn(4);

        assertThatThrownBy(() -> service.apply(request(MONDAY, FRIDAY), ASHA))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Not enough CASUAL leave: 4 days available, 5 requested.");
        verify(requestRepository, never()).save(any());
    }

    @Test
    void anInactiveEmployeeCannotApply() {
        asha.deactivate();

        assertThatThrownBy(() -> service.apply(request(MONDAY, FRIDAY), ASHA)).isInstanceOf(ForbiddenException.class);
    }

    // ------------------------------------------------------------------ view

    @Test
    void aColleagueCannotSeeTheRequest() {
        when(requestRepository.findById(30L)).thenReturn(Optional.of(pending()));

        assertThat(service.get(30L, ASHA).id()).isEqualTo(30L);
        assertThatThrownBy(() -> service.get(30L, new AuthenticatedUser(6L, Role.EMPLOYEE)))
                .isInstanceOf(ForbiddenException.class);
    }

    // ------------------------------------------------------------------ update and delete

    @Test
    void updateChangesAPendingRequestWithoutClashingWithItself() {
        givenLocked(pending());

        LeaveRequestResponse updated = service.update(30L, request(MONDAY, MONDAY.plusDays(1)), ASHA);

        assertThat(updated.workingDays()).isEqualTo(2);
        verify(requestRepository).existsOverlapping(5L, MONDAY, MONDAY.plusDays(1),
                LeaveRequestServiceImpl.ACTIVE_STATUSES, 30L);
        verify(balanceService).availableDays(asha, LeaveType.CASUAL, 2027, 30L);
    }

    @Test
    void onlyTheEmployeeCanChangeOrDeleteTheirRequest() {
        givenLocked(pending());
        AuthenticatedUser admin = new AuthenticatedUser(1L, Role.ADMIN);

        assertThatThrownBy(() -> service.update(30L, request(MONDAY, FRIDAY), admin))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(30L, admin)).isInstanceOf(ForbiddenException.class);
        verify(requestRepository, never()).delete(any(LeaveRequest.class));
    }

    @Test
    void aDecidedRequestCannotBeChangedOrDeleted() {
        LeaveRequest rejected = pending();
        ReflectionTestUtils.setField(rejected, "status", LeaveStatus.REJECTED);
        givenLocked(rejected);

        assertThatThrownBy(() -> service.update(30L, request(MONDAY, FRIDAY), ASHA))
                .isInstanceOf(ConflictException.class).hasMessageContaining("This one is REJECTED");
        assertThatThrownBy(() -> service.delete(30L, ASHA)).isInstanceOf(ConflictException.class);
        verify(requestRepository, never()).delete(any(LeaveRequest.class));
    }

    @Test
    void deleteRemovesAPendingRequest() {
        LeaveRequest pending = pending();
        givenLocked(pending);

        service.delete(30L, ASHA);

        verify(requestRepository).delete(pending);
    }

    // ------------------------------------------------------------------ approve, reject, cancel

    @Test
    void approvalTakesTheDaysAndRecordsTheDecision() {
        LeaveRequest pending = pending();
        givenLocked(pending);
        when(employeeRepository.getReferenceById(1L)).thenReturn(withId(new Employee("Meera", "Iyer",
                "meera@example.com", "Engineering", "Lead", LocalDate.of(2020, 1, 1), null), 1L));

        LeaveRequestResponse approved = service.approve(30L, "Enjoy", new AuthenticatedUser(1L, Role.ADMIN));

        assertThat(approved.status()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(approved.decidedBy().name()).isEqualTo("Meera Iyer");
        assertThat(approved.decisionComment()).isEqualTo("Enjoy");
        assertThat(approved.decidedAt()).isEqualTo(LocalDate.of(2027, 3, 1).atTime(11, 30));
        verify(balanceService).deduct(asha, LeaveType.CASUAL, 2027, 5);
        verify(events).publishEvent(new LeaveDecidedEvent(30L, "asha@example.com", "Asha", LeaveType.CASUAL,
                MONDAY, FRIDAY, 5, LeaveStatus.APPROVED, "Meera Iyer", "Enjoy"));
    }

    @Test
    void theEmployeesManagerCanDecideButNotAnotherManager() {
        asha = withId(new Employee("Asha", "Rao", "asha@example.com", "Engineering", "Developer",
                LocalDate.of(2024, 4, 1), withId(new Employee("Meera", "Iyer", "meera@example.com", "Engineering",
                        "Lead", LocalDate.of(2020, 1, 1), null), 1L)), 5L);
        givenLocked(pending());
        when(employeeRepository.getReferenceById(1L)).thenReturn(asha.getManager());

        assertThatThrownBy(() -> service.reject(30L, "No", new AuthenticatedUser(2L, Role.MANAGER)))
                .isInstanceOf(ForbiddenException.class);
        verify(events, never()).publishEvent(any(Object.class));
        assertThat(service.reject(30L, "Busy week", new AuthenticatedUser(1L, Role.MANAGER)).status())
                .isEqualTo(LeaveStatus.REJECTED);
        verify(balanceService, never()).deduct(any(), any(), anyInt(), anyInt());
    }

    @Test
    void nobodyDecidesOnTheirOwnLeaveNotEvenAnAdministrator() {
        givenLocked(pending());

        assertThatThrownBy(() -> service.approve(30L, null, new AuthenticatedUser(5L, Role.ADMIN)))
                .isInstanceOf(ForbiddenException.class);
        verify(balanceService, never()).deduct(any(), any(), anyInt(), anyInt());
    }

    @Test
    void aRequestIsDecidedOnlyOnce() {
        LeaveRequest approved = pending();
        ReflectionTestUtils.setField(approved, "status", LeaveStatus.APPROVED);
        givenLocked(approved);

        assertThatThrownBy(() -> service.approve(30L, null, new AuthenticatedUser(1L, Role.ADMIN)))
                .isInstanceOf(ConflictException.class).hasMessageContaining("already been decided");
        verify(balanceService, never()).deduct(any(), any(), anyInt(), anyInt());
    }

    @Test
    void cancellingApprovedLeaveBeforeItStartsGivesTheDaysBack() {
        LeaveRequest approved = pending();
        ReflectionTestUtils.setField(approved, "status", LeaveStatus.APPROVED);
        givenLocked(approved);

        assertThat(service.cancel(30L, ASHA).status()).isEqualTo(LeaveStatus.CANCELLED);
        verify(balanceService).restore(asha, LeaveType.CASUAL, 2027, 5);
    }

    @Test
    void cancellingAPendingRequestGivesNothingBack() {
        givenLocked(pending());

        assertThat(service.cancel(30L, ASHA).status()).isEqualTo(LeaveStatus.CANCELLED);
        verify(balanceService, never()).restore(any(), any(), anyInt(), anyInt());
    }

    @Test
    void approvedLeaveThatHasStartedCannotBeCancelled() {
        LeaveRequest started = withId(new LeaveRequest(asha, LeaveType.CASUAL, LocalDate.of(2027, 3, 1),
                LocalDate.of(2027, 3, 2), 2, "Trip"), 30L);
        ReflectionTestUtils.setField(started, "status", LeaveStatus.APPROVED);
        givenLocked(started);

        assertThatThrownBy(() -> service.cancel(30L, ASHA)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.cancel(30L, new AuthenticatedUser(1L, Role.ADMIN)))
                .isInstanceOf(ForbiddenException.class);
        verify(balanceService, never()).restore(any(), any(), anyInt(), anyInt());
    }

    // ------------------------------------------------------------------ helpers

    /** Answers the two queries that lock a request: whose it is, then the request itself. */
    private void givenLocked(LeaveRequest request) {
        ReflectionTestUtils.setField(request, "employee", asha);
        when(requestRepository.findEmployeeIdById(30L)).thenReturn(Optional.of(5L));
        when(requestRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(request));
    }

    private LeaveRequest pending() {
        return withId(new LeaveRequest(asha, LeaveType.CASUAL, MONDAY, FRIDAY, 5, "Family function"), 30L);
    }

    private static LeaveRequestRequest request(LocalDate start, LocalDate end) {
        return new LeaveRequestRequest(LeaveType.CASUAL, start, end, "Family function");
    }

    private static <T> T withId(T entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }
}
