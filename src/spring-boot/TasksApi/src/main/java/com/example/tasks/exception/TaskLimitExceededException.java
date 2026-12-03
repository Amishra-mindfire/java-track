package com.example.tasks.exception;

/**
 * Thrown when creating a task would exceed the configured limit of open tasks.
 * {@link GlobalExceptionHandler} turns it into a 409 response.
 */
public class TaskLimitExceededException extends RuntimeException {

    /**
     * Creates the exception with a message naming the limit.
     *
     * @param maxOpenTasks the configured limit
     */
    public TaskLimitExceededException(int maxOpenTasks) {
        super("Cannot have more than " + maxOpenTasks + " open tasks");
    }
}
