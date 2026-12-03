package com.example.tasks.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings for the Task API, bound from properties that start with {@code tasks.}.
 * <p>
 * {@code @ConfigurationProperties} maps {@code tasks.max-open-tasks} onto {@code maxOpenTasks}
 * (Spring accepts kebab-case, camelCase and environment variables such as {@code TASKS_MAX_OPEN_TASKS}).
 * The record is registered as a bean by {@code @ConfigurationPropertiesScan} on the application class.
 *
 * @param maxOpenTasks the most tasks that may be open (not done) at once; 10 if not configured
 */
@ConfigurationProperties(prefix = "tasks")
public record TaskProperties(@DefaultValue("10") int maxOpenTasks) {
}
