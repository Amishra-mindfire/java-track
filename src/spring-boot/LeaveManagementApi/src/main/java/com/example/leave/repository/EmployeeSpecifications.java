package com.example.leave.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.example.leave.dto.EmployeeFilter;
import com.example.leave.entity.Employee;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

/**
 * Builds the WHERE clause for listing employees. A specification adds only the conditions that are
 * needed, where a fixed query would have to cover every combination of filters.
 */
public final class EmployeeSpecifications {

    private static final char ESCAPE = '\\';

    private EmployeeSpecifications() {
        // static methods only
    }

    /**
     * @param filter the requested restrictions
     * @return a condition that combines all of them, or matches everyone if there are none
     */
    public static Specification<Employee> matching(EmployeeFilter filter) {
        return (employee, query, builder) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (filter.department() != null) {
                // MySQL ignores upper and lower case here, through the collation of the database.
                conditions.add(builder.equal(employee.get("department"), filter.department()));
            }
            if (filter.status() != null) {
                conditions.add(builder.equal(employee.get("status"), filter.status()));
            }
            if (filter.managerId() != null) {
                conditions.add(builder.equal(employee.get("manager").get("id"), filter.managerId()));
            }
            if (filter.search() != null) {
                conditions.add(contains(filter.search(), employee, builder));
            }
            return builder.and(conditions.toArray(Predicate[]::new));
        };
    }

    /** The full name is compared as one text, so that "asha rao" finds Asha Rao. */
    private static Predicate contains(String search, Root<Employee> employee, CriteriaBuilder builder) {
        String pattern = "%" + escape(search.toLowerCase(Locale.ROOT)) + "%";
        Expression<String> fullName = builder.concat(
                builder.concat(employee.get("firstName"), " "), employee.get("lastName"));
        return builder.or(
                builder.like(builder.lower(fullName), pattern, ESCAPE),
                builder.like(employee.get("email"), pattern, ESCAPE));
    }

    /** In LIKE, % and _ stand for any text. Escaped, a user can search for these characters too. */
    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
