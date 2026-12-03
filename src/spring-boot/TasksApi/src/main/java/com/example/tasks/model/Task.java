package com.example.tasks.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * A to-do item exposed by the Task API.
 * <p>
 * The constraints on {@code title} are checked only where a {@code Task} parameter is marked
 * with {@code @Valid}, such as the request bodies in the controller.
 *
 * @param id    unique identifier assigned by the repository; {@code null} for a task not yet created
 * @param title short description of the task; must not be blank and at most 255 characters
 * @param done  whether the task has been completed
 */
public record Task(Long id, @NotBlank @Size(max = 255) String title, boolean done) {
}
