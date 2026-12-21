package com.example.leave.service;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave.aspect.AuditAction;
import com.example.leave.aspect.Audited;
import com.example.leave.dto.ChangePasswordRequest;
import com.example.leave.dto.LoginRequest;
import com.example.leave.dto.TokenResponse;
import com.example.leave.entity.Employee;
import com.example.leave.entity.UserAccount;
import com.example.leave.exception.BusinessRuleException;
import com.example.leave.exception.InvalidCredentialsException;
import com.example.leave.repository.UserAccountRepository;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.security.JwtTokenService;
import com.example.leave.validation.PasswordRules;

/**
 * Default implementation of {@link AuthService}.
 */
@Service
@Transactional(readOnly = true)
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService tokenService;

    /**
     * Checked when the email is unknown, so that the answer takes as long as for a wrong password.
     * Otherwise the response time would tell which emails have an account.
     */
    private final String dummyHash;

    /**
     * @param userAccountRepository logins
     * @param passwordEncoder       checks passwords against their hash
     * @param tokenService          creates the token
     */
    public AuthServiceImpl(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder,
                           JwtTokenService tokenService) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @Override
    public TokenResponse login(LoginRequest request) {
        // A password BCrypt cannot hash cannot be anyone's password.
        boolean usable = PasswordRules.fitsBcrypt(request.password());
        Optional<UserAccount> account = userAccountRepository.findByEmail(request.email());
        String hash = account.map(UserAccount::getPasswordHash).orElse(dummyHash);
        boolean matches = usable && passwordEncoder.matches(request.password(), hash);
        if (account.isEmpty() || !matches || !account.get().getEmployee().isActive()) {
            // The email is not logged: someone could have typed their password into the email field.
            log.info("Login failed");
            throw new InvalidCredentialsException();
        }
        Employee employee = account.get().getEmployee();
        log.info("Employee {} logged in", employee.getId());
        return tokenService.issue(employee.getId(), employee.getRole());
    }

    @Override
    @Transactional
    @Audited(AuditAction.CHANGE_PASSWORD)
    public void changePassword(AuthenticatedUser user, ChangePasswordRequest request) {
        UserAccount account = userAccountRepository.findByEmployeeId(user.employeeId())
                .orElseThrow(InvalidCredentialsException::new);
        if (!PasswordRules.fitsBcrypt(request.currentPassword())
                || !passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        if (request.newPassword().equals(request.currentPassword())) {
            throw new BusinessRuleException("The new password must be different from the current one.");
        }
        account.changePassword(passwordEncoder.encode(request.newPassword()));
        log.info("Employee {} changed their password", user.employeeId());
    }
}
