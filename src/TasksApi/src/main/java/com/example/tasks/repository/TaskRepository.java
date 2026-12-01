package com.example.tasks.repository;

import com.example.tasks.model.Task;

import java.util.List;
import java.util.Optional;

/**
 * Data access for {@link Task} records.
 * <p>
 * Callers depend on this interface rather than a concrete class, so the storage
 * (in memory today, a database later) can be swapped without changing them.
 */
public interface TaskRepository {

    /**
     * Returns every stored task.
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
     * Stores a new task and assigns it an id. Any id on the input is ignored.
     *
     * @param task the task to store
     * @return the stored task, including its new id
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
     * Removes a task.
     *
     * @param id the id of the task to remove
     * @return {@code true} if a task was removed, {@code false} if no task had that id
     */
    boolean delete(long id);

}
