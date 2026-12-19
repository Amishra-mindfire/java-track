package com.example.leave.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.leave.dto.CreateEmployeeRequest;
import com.example.leave.dto.EmployeeResponse;
import com.example.leave.entity.EmployeeStatus;
import com.example.leave.entity.Role;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.service.EmployeeService;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * Tests when {@link AdminAccountInitializer} creates the first administrator. The settings are records
 * that differ per test, so the initializer is created in each test instead of with {@code @InjectMocks}.
 */
@ExtendWith(MockitoExtension.class)
class AdminAccountInitializerTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-04T04:00:00Z"), ZoneId.of("Asia/Kolkata"));
    private static ValidatorFactory factory;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private EmployeeService employeeService;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void createsTheAdministratorWhenThereIsNone() {
        when(employeeService.create(any())).thenReturn(new EmployeeResponse(1L, "System", "Administrator",
                "admin@example.com", "Administration", "Administrator", LocalDate.of(2027, 1, 4),
                EmployeeStatus.ACTIVE, Role.ADMIN, null));

        initializer("Admin@Example.com", "Admin@12345").run(null);

        ArgumentCaptor<CreateEmployeeRequest> request = ArgumentCaptor.forClass(CreateEmployeeRequest.class);
        verify(employeeService).create(request.capture());
        assertThat(request.getValue().role()).isEqualTo(Role.ADMIN);
        assertThat(request.getValue().employee().email()).isEqualTo("admin@example.com");
        assertThat(request.getValue().employee().joiningDate()).isEqualTo(LocalDate.of(2027, 1, 4));
    }

    @Test
    void doesNothingWhenAnActiveAdministratorExists() {
        when(employeeRepository.existsByRoleAndStatus(Role.ADMIN, EmployeeStatus.ACTIVE)).thenReturn(true);

        initializer("admin@example.com", "Admin@12345").run(null);

        verify(employeeService, never()).create(any());
    }

    @Test
    void doesNothingWithoutEmailAndPassword() {
        initializer("", null).run(null);

        verify(employeeService, never()).create(any());
    }

    @Test
    void stopsTheStartupForAWeakPassword() {
        assertThatThrownBy(() -> initializer("admin@example.com", "admin").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_PASSWORD")
                .hasMessageNotContaining("admin\"");
        verify(employeeService, never()).create(any());
    }

    private AdminAccountInitializer initializer(String email, String password) {
        Validator validator = factory.getValidator();
        return new AdminAccountInitializer(new AdminProperties(email, password), employeeRepository,
                employeeService, validator, CLOCK);
    }
}
