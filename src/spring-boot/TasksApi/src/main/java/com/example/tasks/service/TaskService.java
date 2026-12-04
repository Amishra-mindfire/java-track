package com.example.tasks.service;

import com.example.tasks.model.Task;

import java.util.List;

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
     * @return the task
     * @throws com.example.tasks.exception.TaskNotFoundException if no task has that id
     */
    Task findById(long id);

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
     * @return the updated task
     * @throws com.example.tasks.exception.TaskNotFoundException if no task has that id
     */
    Task update(long id, Task task);

    /**
     * Deletes a task.
     *
     * @param id the id of the task to delete
     * @throws com.example.tasks.exception.TaskNotFoundException if no task has that id
     */
    void delete(long id);

    /**
     * Creates several tasks as one unit: either all of them are created or none are.
     *
     * @param tasks the tasks to create; any ids are ignored
     * @return the created tasks, including their new ids, in the same order
     * @throws com.example.tasks.exception.TaskLimitExceededException if the tasks would exceed
     *         the open-task limit; nothing is created
     */
    List<Task> createAll(List<Task> tasks);

}
