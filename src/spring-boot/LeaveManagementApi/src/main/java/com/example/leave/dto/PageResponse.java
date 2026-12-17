package com.example.leave.dto;

import java.util.List;

import org.springframework.data.domain.Page;

/**
 * One page of a list. Spring's own {@link Page} is not returned directly, because its JSON format is
 * an internal detail that can change between versions.
 *
 * @param content       the items on this page
 * @param page          page number, starting at 0
 * @param size          maximum number of items per page
 * @param totalElements number of items on all pages together
 * @param totalPages    number of pages
 * @param <T>           type of the items
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    /**
     * @param page a page from Spring Data, already converted to DTOs
     * @param <T>  type of the items
     * @return the same page in the API's format
     */
    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(),
                page.getTotalPages());
    }
}
