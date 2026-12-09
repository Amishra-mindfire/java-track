package com.example.banking.auth.config;

import java.time.Clock;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.banking.auth.model.AppUser;
import com.example.banking.auth.repository.UserRepository;
import com.example.banking.common.security.Role;

/**
 * Creates the staff (ADMIN) login at startup if it does not exist yet, since there is no public
 * way to register staff. Its email and password come from {@code banking.security.admin-*}.
 */
@Component
public class AdminUserInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminUserInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties properties;
    private final Clock clock;

    /**
     * @param userRepository  login storage
     * @param passwordEncoder BCrypt hashing for the admin password
     * @param properties      admin email and password
     * @param clock           source of the creation time
     */
    public AdminUserInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder,
                                SecurityProperties properties, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Inserts the admin login once; later startups find it and do nothing.
     *
     * @param args the application's command-line arguments (unused)
     */
    @Override
    public void run(ApplicationArguments args) {
        String email = properties.adminEmail().toLowerCase();
        if (userRepository.existsByUsername(email)) {
            return;
        }
        userRepository.insert(new AppUser(email, passwordEncoder.encode(properties.adminPassword()),
                Role.ADMIN, null, LocalDateTime.now(clock)));
        log.info("Created admin login {}", email);
    }
}
