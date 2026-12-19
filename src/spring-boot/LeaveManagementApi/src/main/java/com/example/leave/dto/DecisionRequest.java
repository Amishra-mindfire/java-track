package com.example.leave.dto;

import com.example.leave.validation.InputNormalizer;

import jakarta.validation.constraints.Size;

/**
 * Optional comment sent when approving a request.
 *
 * @param comment a note for the employee; may be null
 */
public record DecisionRequest(@Size(max = 500, message = "Comment can have at most 500 characters") String comment) {

    /** Cleans up the comment, and treats an empty one as none. */
    public DecisionRequest {
        comment = InputNormalizer.text(comment);
        if (comment != null && comment.isEmpty()) {
            comment = null;
        }
    }
}
