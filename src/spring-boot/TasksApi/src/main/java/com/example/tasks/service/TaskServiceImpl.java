package com.example.tasks.service;

import com.example.tasks.model.Task;
import com.example.tasks.repository.TaskRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Default {@link TaskService}, which currently passes every call through to the {@link TaskRepository}.
 * <p>
 * {@code @Service} registers this class as a singleton bean; because it's the only class
 * implementing {@link TaskService}, Spring injects it wherever a {@code TaskService} is needed.
 */
@Service
public class TaskServiceImpl implements TaskService {

    /** Storage for tasks; injected by Spring through the constructor. */
    private final TaskRepository taskRepository;

    /**
     * Single constructor, so Spring uses it for injection without needing {@code @Autowired}.
     *
     * @param taskRepository the bean implementing {@link TaskRepository} ({@link com.example.tasks.repository.InMemoryTaskRepository} today)
     */
    public TaskServiceImpl(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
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
     * Delegates to {@link TaskRepository#findById(long)}.
     */
    @Override
    public Optional<Task> findById(long id) {
        return taskRepository.findById(id);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Delegates to {@link TaskRepository#create(Task)}.
     */
    @Override
    public Task create(Task task) {
        return taskRepository.create(task);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Delegates to {@link TaskRepository#update(long, Task)}.
     */
    @Override
    public Optional<Task> update(long id, Task task) {
        return taskRepository.update(id, task);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Delegates to {@link TaskRepository#delete(long)}.
     */
    @Override
    public boolean delete(long id) {
        return taskRepository.delete(id);
    }
}
