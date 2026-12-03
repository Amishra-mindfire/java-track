package com.example.tasks;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the Task API.
 * <p>
 * {@code @SpringBootApplication} turns on auto-configuration and component scanning of this
 * package and its sub-packages, which is how the controller, service and repository beans are found.
 * {@code @ConfigurationPropertiesScan} finds {@code @ConfigurationProperties} classes such as
 * {@link com.example.tasks.config.TaskProperties} and registers them as beans.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class TasksApplication {

	/**
	 * Called by Spring, which registers this class as a configuration bean. It must not be
	 * private, because Spring creates a subclass of configuration classes at runtime.
	 */
	public TasksApplication() {
	}

	/**
	 * Starts the embedded web server and the Spring application context.
	 *
	 * @param args command-line arguments, which can override application properties
	 */
	public static void main(String[] args) {
		SpringApplication.run(TasksApplication.class, args);
	}

}
