package com.example.leave.dto;

import com.example.leave.validation.InputNormalizer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Sent when rejecting a request. Unlike approving, a reason is required: the employee should know why.
 *
 * @param comment why the request is rejected
 */
public record RejectionRequest(
        @NotBlank(message = "A reason is required to reject a request")
        @Size(max = 500, message = "Comment can have at most 500 characters") String comment) {

    /** Cleans up the comment, so that validation sees what would be stored. */
    public RejectionRequest {
        comment = InputNormalizer.text(comment);
    }
}
