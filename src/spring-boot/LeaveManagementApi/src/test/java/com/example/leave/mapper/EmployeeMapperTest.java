package com.example.leave.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.leave.dto.EmployeeRequest;
import com.example.leave.dto.EmployeeResponse;
import com.example.leave.dto.EmployeeSummary;
import com.example.leave.entity.Employee;
import com.example.leave.entity.EmployeeStatus;
import com.example.leave.entity.Role;

/**
 * Tests that {@link EmployeeMapper} copies every field to the right place.
 */
class EmployeeMapperTest {

    private static final LocalDate JOINED = LocalDate.of(2024, 4, 1);

    private final EmployeeMapper mapper = new EmployeeMapper();

    @Test
    void copiesEveryFieldFromRequestToResponse() {
        Employee manager = new Employee("Meera", "Iyer", "meera@example.com", "Engineering", "Lead", JOINED, null);
        ReflectionTestUtils.setField(manager, "id", 3L);
        EmployeeRequest request = new EmployeeRequest("Asha", "Rao", "asha@example.com", "Engineering",
                "Developer", JOINED, 3L);

        EmployeeResponse response = mapper.toResponse(mapper.toEntity(request, manager));

        assertThat(response).isEqualTo(new EmployeeResponse(null, "Asha", "Rao", "asha@example.com",
                "Engineering", "Developer", JOINED, EmployeeStatus.ACTIVE, Role.EMPLOYEE, new EmployeeSummary(3L, "Meera Iyer")));
    }

    @Test
    void updateReplacesTheDetailsButKeepsTheStatus() {
        Employee employee = new Employee("Asha", "Rao", "asha@example.com", "Engineering", "Developer", JOINED, null);
        employee.deactivate();

        mapper.update(new EmployeeRequest("Asha", "Nair", "asha.nair@example.com", "Sales", "Analyst",
                JOINED.plusDays(1), null), null, employee);

        assertThat(mapper.toResponse(employee)).isEqualTo(new EmployeeResponse(null, "Asha", "Nair",
                "asha.nair@example.com", "Sales", "Analyst", JOINED.plusDays(1), EmployeeStatus.INACTIVE, Role.EMPLOYEE, null));
    }
}
