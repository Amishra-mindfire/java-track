package com.example.tasks.service;

import com.example.tasks.config.TaskProperties;
import com.example.tasks.exception.TaskLimitExceededException;
import com.example.tasks.exception.TaskNotFoundException;
import com.example.tasks.model.Task;
import com.example.tasks.repository.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Default {@link TaskService}, which reads and writes tasks through the {@link TaskRepository}
 * and throws {@link TaskNotFoundException} when a task doesn't exist. It also enforces the
 * open-task limit from {@link TaskProperties}.
 * <p>
 * {@code @Service} registers this class as a singleton bean; because it's the only class
 * implementing {@link TaskService}, Spring injects it wherever a {@code TaskService} is needed.
 */
@Service
public class TaskServiceImpl implements TaskService {

    /** Logger for this class; SLF4J sends output to Logback, which Spring Boot configures. */
    private static final Logger log = LoggerFactory.getLogger(TaskServiceImpl.class);

    /** Storage for tasks; injected by Spring through the constructor. */
    private final TaskRepository taskRepository;

    /** Configured limits; bound from {@code tasks.*} properties and injected by Spring. */
    private final TaskProperties taskProperties;

    /**
     * Single constructor, so Spring uses it for injection without needing {@code @Autowired}.
     *
     * @param taskRepository the bean implementing {@link TaskRepository} for the active profile
     * @param taskProperties settings bound from {@code tasks.*} properties
     */
    public TaskServiceImpl(TaskRepository taskRepository, TaskProperties taskProperties) {
        this.taskRepository = taskRepository;
        this.taskProperties = taskProperties;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Delegates to {@link TaskRepository#findAll()}.
     */
    @Override
    public List<Task> findAll() {
        return taskRepository.findAll();
    }

    /**
     * {@inheritDoc}
     * <p>
     * Throws when {@link TaskRepository#findById(long)} returns an empty result.
     */
    @Override
    public Task findById(long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    /**
     * {@inheritDoc}
     * <p>
     * Throws {@link TaskLimitExceededException} if the number of open tasks has already reached
     * {@link TaskProperties#maxOpenTasks()}.
     */
    @Override
    public Task create(Task task) {
        long openTasks = taskRepository.findAll()
                .stream()
                .filter(t -> !t.done())
                .count();

        if (openTasks >= taskProperties.maxOpenTasks()) {
            throw new TaskLimitExceededException(taskProperties.maxOpenTasks());
        }
        Task created = taskRepository.create(task);
        log.info("Created task {}", created.id());
        return created;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Throws when {@link TaskRepository#update(long, Task)} returns an empty result.
     */
    @Override
    public Task update(long id, Task task) {
        return taskRepository.update(id, task)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    /**
     * {@inheritDoc}
     * <p>
     * Throws when {@link TaskRepository#delete(long)} reports that nothing was deleted.
     */
    @Override
    public void delete(long id) {
        if (!taskRepository.delete(id)) {
            throw new TaskNotFoundException(id);
        }
        log.info("Deleted task {}", id);
    }

    /**
     * {@inheritDoc}
     * <p>
     * {@code @Transactional} runs the whole method in one database transaction: Spring commits it if
     * the method returns normally and rolls it back if a {@code RuntimeException} escapes. The calls
     * to {@link #create(Task)} are made on {@code this}, so they bypass Spring's proxy: they still run
     * inside this transaction, but {@code LoggingAspect} doesn't time them.
     */
    @Override
    @Transactional
    public List<Task> createAll(List<Task> tasks) {
        return tasks.stream()
                .map(this::create)
                .toList();
    }
}
