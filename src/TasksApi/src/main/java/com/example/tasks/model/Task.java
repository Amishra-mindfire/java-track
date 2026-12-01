package com.example.tasks.model;

/**
 * A to-do item exposed by the Task API.
 *
 * @param id    unique identifier assigned by the repository; {@code null} for a task not yet created
 * @param title short description of the task
 * @param done  whether the task has been completed
 */
public record Task(Long id, String title, boolean done) {
}
