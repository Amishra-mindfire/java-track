package com.example.tasks.exception;

/**
 * Thrown when no task exists with the requested id.
 * <p>
 * It extends {@link RuntimeException} (unchecked), so methods don't need {@code throws} clauses.
 * {@link GlobalExceptionHandler} turns it into a 404 response.
 */
public class TaskNotFoundException extends RuntimeException {

    /**
     * Creates the exception with a message naming the missing id.
     *
     * @param id the id that was not found
     */
    public TaskNotFoundException(long id) {
        super("Task " + id + " not found");
    }
}
