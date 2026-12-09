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
        return customer;
    }

    @Override
    @Transactional(readOnly = true)
    public TokenResponse login(String email, String password) {
        AppUser user = userRepository.findByUsername(email).orElse(null);
        if (user == null) {
            passwordEncoder.matches(password, dummyHash);
            throw new InvalidCredentialsException();
        }
        if (!passwordEncoder.matches(password, user.passwordHash())) {
            throw new InvalidCredentialsException();
        }
        return tokenService.issueToken(user);
    }
}
