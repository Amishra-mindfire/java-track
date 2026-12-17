package com.example.leave.validation;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.example.leave.exception.InvalidRequestException;

/**
 * Checks the {@code sort} parameter of lists.
 */
public final class SortValidator {

    private SortValidator() {
        // static methods only
    }

    /**
     * Allows sorting by the given fields only. Without this check an unknown field would end in a 500,
     * and a client could sort by fields the API does not show.
     * <p>
     * The ID is added as the last criterion. Rows that are equal otherwise have no fixed order, so the
     * same row could appear on two pages while another is missing.
     *
     * @param pageable the requested page and order
     * @param allowed  fields that may be sorted by
     * @return the same page with the ID as the last criterion
     * @throws InvalidRequestException if another field is requested
     */
    public static Pageable validated(Pageable pageable, List<String> allowed) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw new InvalidRequestException("Sorting is possible by: " + String.join(", ", allowed) + ".");
            }
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                pageable.getSort().and(Sort.by("id")));
    }
}
