package com.example.leave.config;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.example.leave.dto.CreateEmployeeRequest;
import com.example.leave.dto.EmployeeRequest;
import com.example.leave.entity.EmployeeStatus;
import com.example.leave.entity.Role;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.service.EmployeeService;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

/**
 * Creates the first administrator when the application starts.
 * <p>
 * Only an administrator can add employees, so a new database needs one to begin with. The email and
 * password come from the {@code ADMIN_EMAIL} and {@code ADMIN_PASSWORD} environment variables rather than
 * from a file in the project, and nothing happens once an active administrator exists.
 */
@Component
public class AdminAccountInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final AdminProperties properties;
    private final EmployeeRepository employeeRepository;
    private final EmployeeService employeeService;
    private final Validator validator;
    private final Clock clock;

    /**
     * @param properties         email and password of the first administrator
     * @param employeeRepository to find out whether an administrator exists
     * @param employeeService    creates the administrator with the same rules as the API
     * @param validator          checks the values with the same rules as the API
     * @param clock              today's date, used as the joining date
     */
    public AdminAccountInitializer(AdminProperties properties, EmployeeRepository employeeRepository,
                                   EmployeeService employeeService, Validator validator, Clock clock) {
        this.properties = properties;
        this.employeeRepository = employeeRepository;
        this.employeeService = employeeService;
        this.validator = validator;
        this.clock = clock;
    }

    /**
     * Creates the administrator if needed and possible.
     *
     * @param args the command-line arguments; not used
     * @throws IllegalStateException if the given email or password breaks the rules, so the problem
     *                               is fixed before anyone relies on the account
     */
    @Override
    public void run(ApplicationArguments args) {
        if (employeeRepository.existsByRoleAndStatus(Role.ADMIN, EmployeeStatus.ACTIVE)) {
            return;
        }
        if (!properties.isComplete()) {
            log.warn("No administrator exists. Set ADMIN_EMAIL and ADMIN_PASSWORD and restart to create one.");
            return;
        }
        CreateEmployeeRequest request = new CreateEmployeeRequest(
                new EmployeeRequest("System", "Administrator", properties.email(), "Administration",
                        "Administrator", LocalDate.now(clock), null),
                Role.ADMIN, properties.password());
        Set<ConstraintViolation<CreateEmployeeRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new IllegalStateException("ADMIN_EMAIL or ADMIN_PASSWORD is invalid: " + violations.stream()
                    .map(ConstraintViolation::getMessage).sorted().collect(Collectors.joining("; ")));
        }
        Long id = employeeService.create(request).id();
        log.info("Administrator created as employee {}", id);
    }
}
