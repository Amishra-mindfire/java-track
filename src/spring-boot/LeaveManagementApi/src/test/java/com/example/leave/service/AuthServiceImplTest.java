package com.example.leave.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.leave.dto.ChangePasswordRequest;
import com.example.leave.dto.LoginRequest;
import com.example.leave.dto.TokenResponse;
import com.example.leave.entity.Employee;
import com.example.leave.entity.Role;
import com.example.leave.entity.UserAccount;
import com.example.leave.exception.BusinessRuleException;
import com.example.leave.exception.InvalidCredentialsException;
import com.example.leave.repository.UserAccountRepository;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.security.JwtTokenService;

/**
 * Unit tests for the login and password rules in {@link AuthServiceImpl}. The repository and the token service are
 * mocks; the password encoder is real, with fewer rounds so the tests stay fast.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String PASSWORD = "Secret@123";
    private static final AuthenticatedUser USER = new AuthenticatedUser(5L, Role.EMPLOYEE);
    private static final TokenResponse TOKEN = new TokenResponse("token", "Bearer", 1800);

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private JwtTokenService tokenService;

    @InjectMocks
    private AuthServiceImpl service;

    @Test
    void rightPasswordGivesATokenWithTheEmployeesRole() {
        Employee employee = givenAccount("asha@example.com");
        employee.changeRole(Role.MANAGER);
        when(tokenService.issue(5L, Role.MANAGER)).thenReturn(TOKEN);

        assertThat(service.login(new LoginRequest("Asha@Example.com ", PASSWORD))).isEqualTo(TOKEN);
    }

    @Test
    void wrongPasswordIsRefused() {
        givenAccount("asha@example.com");

        assertThatThrownBy(() -> service.login(new LoginRequest("asha@example.com", "Wrong@123")))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(tokenService, never()).issue(any(), any());
    }

    @Test
    void unknownEmailIsRefusedWithTheSameMessageAfterCheckingAPassword() {
        when(userAccountRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nobody@example.com", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Email or password is incorrect.");
        // A hash was still checked, so this answer takes as long as one for a wrong password.
        verify(passwordEncoder).matches(eq(PASSWORD), anyString());
    }

    @Test
    void employeeWhoHasLeftCannotLogIn() {
        givenAccount("asha@example.com").deactivate();

        assertThatThrownBy(() -> service.login(new LoginRequest("asha@example.com", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void passwordTooLongForBcryptIsRefusedInsteadOfFailing() {
        givenAccount("asha@example.com");

        // 30 characters, but 90 bytes: more than BCrypt accepts.
        assertThatThrownBy(() -> service.login(new LoginRequest("asha@example.com", "₹".repeat(30))))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void passwordIsChangedWhenTheCurrentOneIsRight() {
        UserAccount account = givenAccountById();

        service.changePassword(USER, new ChangePasswordRequest(PASSWORD, "Changed@456"));

        assertThat(passwordEncoder.matches("Changed@456", account.getPasswordHash())).isTrue();
    }

    @Test
    void passwordIsNotChangedWhenTheCurrentOneIsWrong() {
        UserAccount account = givenAccountById();
        String before = account.getPasswordHash();

        assertThatThrownBy(() -> service.changePassword(USER, new ChangePasswordRequest("Wrong@123", "Changed@456")))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThat(account.getPasswordHash()).isEqualTo(before);
    }

    @Test
    void newPasswordMustDifferFromTheCurrentOne() {
        givenAccountById();

        assertThatThrownBy(() -> service.changePassword(USER, new ChangePasswordRequest(PASSWORD, PASSWORD)))
                .isInstanceOf(BusinessRuleException.class);
    }

    private UserAccount givenAccountById() {
        UserAccount account = new UserAccount(givenEmployee("asha@example.com"), passwordEncoder.encode(PASSWORD));
        when(userAccountRepository.findByEmployeeId(5L)).thenReturn(Optional.of(account));
        return account;
    }

    private Employee givenAccount(String email) {
        Employee employee = givenEmployee(email);
        UserAccount account = new UserAccount(employee, passwordEncoder.encode(PASSWORD));
        when(userAccountRepository.findByEmail(email)).thenReturn(Optional.of(account));
        return employee;
    }

    private static Employee givenEmployee(String email) {
        Employee employee = new Employee("Asha", "Rao", email, "Engineering", "Developer",
                LocalDate.of(2024, 4, 1), null);
        ReflectionTestUtils.setField(employee, "id", 5L);
        return employee;
    }
}
