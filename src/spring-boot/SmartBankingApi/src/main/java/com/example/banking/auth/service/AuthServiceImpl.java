package com.example.banking.auth.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.banking.auth.dto.RegisterRequest;
import com.example.banking.auth.dto.TokenResponse;
import com.example.banking.auth.exception.InvalidCredentialsException;
import com.example.banking.auth.model.AppUser;
import com.example.banking.auth.repository.UserRepository;
import com.example.banking.common.logging.AuditLog;
import com.example.banking.common.security.Role;
import com.example.banking.customer.exception.DuplicateCustomerException;
import com.example.banking.customer.model.Customer;
import com.example.banking.customer.service.CustomerService;

/**
 * Default {@link AuthService}.
 */
@Service
public class AuthServiceImpl implements AuthService {

    private final CustomerService customerService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService tokenService;
    private final Clock clock;

    /**
     * Hash of a throw-away password, compared against when the email is unknown. That makes a
     * failed login take about as long whether or not the email exists, so response times do not
     * reveal which emails are registered.
     */
    private final String dummyHash;

    /**
     * @param customerService creates the customer profile
     * @param userRepository  login storage
     * @param passwordEncoder BCrypt hashing
     * @param tokenService    issues tokens
     * @param clock           source of the creation time
     */
    public AuthServiceImpl(CustomerService customerService, UserRepository userRepository,
                           PasswordEncoder passwordEncoder, JwtTokenService tokenService, Clock clock) {
        this.customerService = customerService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("unused-dummy-password");
    }

    @Override
    @Transactional
    public Customer register(RegisterRequest request) {
        // A staff login may already use this email even though no customer does.
        if (userRepository.existsByUsername(request.email())) {
            throw new DuplicateCustomerException("email", request.email());
        }
        // Joins this transaction: if creating the login fails, the customer row is rolled back too.
        Customer customer = customerService.register(request.fullName(), request.email(), request.phone(),
                request.dateOfBirth());
        userRepository.insert(new AppUser(customer.email(), passwordEncoder.encode(request.password()),
                Role.CUSTOMER, customer.customerId(), LocalDateTime.now(clock)));
        AuditLog.info("REGISTER customer={} user={}", customer.customerId(), customer.email());
        return customer;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Deliberately not {@code @Transactional}: it is a single read, and a failed login throws, which
     * would roll back a transaction and with it the after-commit audit entry for the failure.
     */
    @Override
    public TokenResponse login(String email, String password) {
        AppUser user = userRepository.findByUsername(email).orElse(null);
        if (user == null) {
            passwordEncoder.matches(password, dummyHash);
            // The password is never logged, not even a wrong one: it may be the user's real
            // password for another site, or this one with a typo.
            AuditLog.warn("LOGIN_FAILED user={} reason=unknown-user", email);
            throw new InvalidCredentialsException();
        }
        if (!passwordEncoder.matches(password, user.passwordHash())) {
            AuditLog.warn("LOGIN_FAILED user={} reason=wrong-password", email);
            throw new InvalidCredentialsException();
        }
        AuditLog.info("LOGIN_SUCCESS user={} role={}", user.username(), user.role());
        return tokenService.issueToken(user);
    }
}
