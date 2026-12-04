package com.example.tasks.controller;

import com.example.tasks.model.Task;
import com.example.tasks.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * REST endpoints for tasks under {@code /api/tasks}.
 * <p>
 * {@code @RestController} is {@code @Controller} + {@code @ResponseBody}, so return values are
 * written to the response body as JSON or XML, depending on the request's {@code Accept} header.
 * {@code @RequestMapping} sets the base route
 * for every method.
 */
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    /** Handles the task operations; injected by Spring through the constructor. */
    private final TaskService taskService;

    /**
     * Single constructor, so Spring injects the {@link TaskService} bean without needing {@code @Autowired}.
     *
     * @param taskService the service handling task operations
     */
    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    /**
     * {@code GET /api/tasks}: lists all tasks.
     *
     * @return all tasks, with status 200
     */
    @GetMapping
    public List<Task> getAll() {
        return taskService.findAll();
    }

    /**
     * {@code GET /api/tasks/{id}}: returns one task. {@code @PathVariable} binds {@code {id}}
     * from the URL path.
     *
     * @param id the task id
     * @return the task, with status 200; a missing id becomes a 404 in {@code GlobalExceptionHandler}
     */
    @GetMapping("/{id}")
    public Task getById(@PathVariable long id) {
        return taskService.findById(id);
    }

    /**
     * {@code POST /api/tasks}: creates a task. {@code @RequestBody} deserializes the JSON body
     * into a {@link Task}; any id sent by the client is ignored. {@code @Valid} checks the constraints
     * on {@link Task} before this method runs; a failure becomes a 400 in {@code GlobalExceptionHandler}.
     *
     * @param task the task to create
     * @return 201 with the created task and a {@code Location} header pointing to it
     */
    @PostMapping
    public ResponseEntity<Task> create(@Valid @RequestBody Task task) {
        Task created = taskService.create(task);
        return ResponseEntity.created(URI.create("/api/tasks/" + created.id())).body(created);
    }

    /**
     * {@code POST /api/tasks/bulk}: creates several tasks in one transaction. {@code List<@Valid Task>}
     * validates every element; a failure becomes a 400 in {@code GlobalExceptionHandler}.
     *
     * @param tasks the tasks to create
     * @return the created tasks, with status 201
     */
    @PostMapping("/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    public List<Task> createAll(@RequestBody List<@Valid Task> tasks) {
        return taskService.createAll(tasks);
    }

    /**
     * {@code PUT /api/tasks/{id}}: replaces a task's title and done flag.
     *
     * @param id   the task id
     * @param task the new values, validated with {@code @Valid}; its id is ignored
     * @return the updated task, with status 200; a missing id becomes a 404 in {@code GlobalExceptionHandler}
     */
    @PutMapping("/{id}")
    public Task update(@PathVariable long id, @Valid @RequestBody Task task) {
        return taskService.update(id, task);
    }

    /**
     * {@code DELETE /api/tasks/{id}}: deletes a task and returns 204. {@code @ResponseStatus} sets
     * that status for a successful call, since the method returns nothing; a missing id becomes
     * a 404 in {@code GlobalExceptionHandler}.
     *
     * @param id the task id
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        taskService.delete(id);
    }
}
