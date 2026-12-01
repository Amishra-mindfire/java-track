package com.example.tasks.service;

import com.example.tasks.model.Task;

import java.util.List;
import java.util.Optional;

/**
 * Business operations on {@link Task}s, used by the web layer.
 */
public interface TaskService {

    /**
     * Returns every task.
     *
     * @return all tasks, or an empty list if there are none
     */
    List<Task> findAll();

    /**
     * Looks up a task by its id.
     *
     * @param id the task id
     * @return the task, or an empty {@link Optional} if no task has that id
     */
    Optional<Task> findById(long id);

    /**
     * Creates a new task. Any id on the input is ignored.
     *
     * @param task the task to create
     * @return the created task, including its new id
     */
    Task create(Task task);

    /**
     * Replaces the title and done flag of an existing task.
     *
     * @param id   the id of the task to update
     * @param task the new values; its id is ignored
     * @return the updated task, or an empty {@link Optional} if no task has that id
     */
    Optional<Task> update(long id, Task task);

    /**
     * Deletes a task.
     *
     * @param id the id of the task to delete
     * @return {@code true} if a task was deleted, {@code false} if no task had that id
     */
    boolean delete(long id);

}
