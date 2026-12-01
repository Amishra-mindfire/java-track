package com.example.tasks.controller;

import com.example.tasks.model.Task;
import com.example.tasks.service.TaskService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * REST endpoints for tasks under {@code /api/tasks}.
 * <p>
 * {@code @RestController} is {@code @Controller} + {@code @ResponseBody}, so return values are
 * written to the response body as JSON. {@code @RequestMapping} sets the base route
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
     * @return 200 with the task, or 404 if no task has that id
     */
    @GetMapping("/{id}")
    public ResponseEntity<Task> getById(@PathVariable long id) {
        return taskService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * {@code POST /api/tasks}: creates a task. {@code @RequestBody} deserializes the JSON body
     * into a {@link Task}; any id sent by the client is ignored.
     *
     * @param task the task to create
     * @return 201 with the created task and a {@code Location} header pointing to it
     */
    @PostMapping
    public ResponseEntity<Task> create(@RequestBody Task task) {
        Task created = taskService.create(task);
        return ResponseEntity.created(URI.create("/api/tasks/" + created.id())).body(created);
    }

    /**
     * {@code PUT /api/tasks/{id}}: replaces a task's title and done flag.
     *
     * @param id   the task id
     * @param task the new values; its id is ignored
     * @return 200 with the updated task, or 404 if no task has that id
     */
    @PutMapping("/{id}")
    public ResponseEntity<Task> update(@PathVariable long id, @RequestBody Task task) {
        return taskService.update(id, task)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * {@code DELETE /api/tasks/{id}}: deletes a task.
     *
     * @param id the task id
     * @return 204 if the task was deleted, or 404 if no task has that id
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        return taskService.delete(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}
