package com.example.leave.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests {@link WorkingDays}. 4 January 2027 is a Monday.
 */
class WorkingDaysTest {

    @ParameterizedTest(name = "{0} to {1}: {2} days")
    @CsvSource({
            "2027-01-04, 2027-01-04, 1",  // one Monday
            "2027-01-04, 2027-01-08, 5",  // Monday to Friday
            "2027-01-08, 2027-01-11, 2",  // Friday to Monday
            "2027-01-09, 2027-01-10, 0",  // only a weekend
            "2027-01-04, 2027-01-17, 10", // two full weeks
            "2027-12-31, 2027-12-31, 1"   // a Friday at the end of the year
    })
    void countsWeekdaysOnly(LocalDate start, LocalDate end, int expected) {
        assertThat(WorkingDays.between(start, end)).isEqualTo(expected);
    }
}
