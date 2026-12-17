package com.example.leave.exception;

import org.springframework.http.HttpStatus;

/**
 * The input is malformed in a way that the validation annotations cannot express. Answered with
 * 400 Bad Request.
 */
public class InvalidRequestException extends LeaveManagementException {

    /**
     * @param message what is wrong with the input
     */
    public InvalidRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, "Malformed request", message);
    }
}
