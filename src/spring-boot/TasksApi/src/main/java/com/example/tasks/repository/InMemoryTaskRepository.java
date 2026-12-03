package com.example.tasks.repository;

import com.example.tasks.model.Task;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * {@link TaskRepository} that keeps tasks in memory; all data is lost when the app stops.
 * <p>
 * {@code @Repository} is a {@code @Component} meant for data access, so component scanning
 * registers this class as a singleton bean. The map and id counter are thread-safe because
 * that single instance serves every request.
 * <p>
 * {@code @Profile("inmemory")} creates this bean only when the {@code inmemory} profile is active.
 */
@Profile("inmemory")
@Repository
public class InMemoryTaskRepository implements TaskRepository {

    /** Stored tasks, keyed by id. */
    private final Map<Long, Task> tasks = new ConcurrentHashMap<>();

    /** Next id to assign; starts at 1 and only ever increases, so ids are never reused. */
    private final AtomicLong nextId = new AtomicLong(1);

    /**
     * Creates an empty repository. Spring calls this once at startup to create the singleton bean.
     */
    public InMemoryTaskRepository() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * Returns a copy, so later changes to the store don't affect the returned list.
     * The order is not guaranteed.
     */
    @Override
    public List<Task> findAll() {
        return new ArrayList<>(tasks.values());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<Task> findById(long id) {
        return Optional.ofNullable(tasks.get(id));
    }

    /**
     * {@inheritDoc}
     * <p>
     * The id comes from an atomic counter, so concurrent requests never get the same id.
     */
    @Override
    public Task create(Task task) {
        long id = nextId.getAndIncrement();
        Task created = new Task(id, task.title(), task.done());
        tasks.put(id, created);
        return created;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Uses {@link Map#computeIfPresent}, so the check that the task exists and the replacement
     * happen as one atomic step.
     */
    @Override
    public Optional<Task> update(long id, Task task) {
        return Optional.ofNullable(tasks.computeIfPresent(id, (key, old) -> new Task(id, task.title(), task.done())));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean delete(long id) {
        return tasks.remove(id) != null;
    }
}
