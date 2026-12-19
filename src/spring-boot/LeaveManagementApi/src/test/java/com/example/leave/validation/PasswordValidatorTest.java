package com.example.leave.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests the rules of {@link ValidPassword}.
 */
class PasswordValidatorTest {

    private final PasswordValidator validator = new PasswordValidator();

    @ParameterizedTest
    @ValueSource(strings = {"Secret@123", "Abcdef1!", "Pässwörd#2027", "A1!" + "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    @NullSource
    void acceptsStrongPasswords(String password) {
        assertThat(validator.isValid(password, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Sec@12",          // too short
            "secret@123",      // no upper case
            "SECRET@123",      // no lower case
            "Secret@abc",      // no digit
            "Secret1234",      // no symbol
            "Secret 1234",     // a space is not a symbol
            "A1!aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", // 65 characters
            "Aa1!₹₹₹₹₹₹₹₹₹₹₹₹₹₹₹₹₹₹₹₹₹₹₹₹" // 28 characters, but 76 bytes
    })
    void refusesWeakOrTooLongPasswords(String password) {
        assertThat(validator.isValid(password, null)).isFalse();
    }
}
