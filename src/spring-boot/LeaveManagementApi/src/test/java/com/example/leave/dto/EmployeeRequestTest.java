package com.example.leave.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * Tests the clean-up and the format rules of {@link EmployeeRequest}.
 */
class EmployeeRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void textIsCleanedUpBeforeValidation() {
        EmployeeRequest request = new EmployeeRequest("  Asha ", "Rao", " Asha.Rao@Example.COM ",
                " Human \t Resources ", "HR  Lead", LocalDate.of(2024, 4, 1), null);

        assertThat(request.firstName()).isEqualTo("Asha");
        assertThat(request.email()).isEqualTo("asha.rao@example.com");
        assertThat(request.department()).isEqualTo("Human Resources");
        assertThat(request.designation()).isEqualTo("HR Lead");
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void eachMissingFieldGetsExactlyOneMessage() {
        EmployeeRequest blank = new EmployeeRequest(" ", "", " ", "", "", null, null);
        EmployeeRequest empty = new EmployeeRequest(null, null, null, null, null, null, null);

        String[] messages = {"First name is required", "Last name is required", "Email is required",
                "Department is required", "Designation is required", "Joining date is required"};
        assertThat(validator.validate(blank)).extracting(ConstraintViolation::getMessage)
                .containsExactlyInAnyOrder(messages);
        assertThat(validator.validate(empty)).extracting(ConstraintViolation::getMessage)
                .containsExactlyInAnyOrder(messages);
    }

    @ParameterizedTest
    @ValueSource(strings = {"asha", "asha@", "@example.com", "asha@example", "asha rao@example.com",
            "asha@example.com@example.com", "asha@example."})
    void invalidEmailsAreRefused(String email) {
        assertThat(validator.validate(withNameAndEmail("Asha", email)))
                .extracting(ConstraintViolation::getMessage).containsExactly("Email must be a valid address");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Zoë", "अनिता", "Mary-Jane", "O'Brien", "K. Asha"})
    void namesFromManyLanguagesAreAccepted(String name) {
        assertThat(validator.validate(withNameAndEmail(name, "asha@example.com"))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Asha1", "<b>Asha</b>", "Asha;"})
    void namesWithOtherCharactersAreRefused(String name) {
        assertThat(validator.validate(withNameAndEmail(name, "asha@example.com"))).hasSize(1);
    }

    private static EmployeeRequest withNameAndEmail(String firstName, String email) {
        return new EmployeeRequest(firstName, "Rao", email, "Engineering", "Developer",
                LocalDate.of(2024, 4, 1), null);
    }
}
