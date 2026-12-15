package com.example.leave;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the Employee Leave and Approval Management API.
 * <p>
 * {@code @SpringBootApplication} scans this package and everything below it for components, and
 * turns on auto-configuration, which sets up the web server and other infrastructure from the
 * dependencies found in the pom. The class sits in the root package so that every layer package
 * is covered by the scan. {@code @ConfigurationPropertiesScan} does the same for the typed
 * settings classes.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class LeaveManagementApplication {

    /**
     * Starts the application context and the embedded web server.
     *
     * @param args command-line arguments; they can override any property, e.g. {@code --server.port=9090}
     */
    public static void main(String[] args) {
        SpringApplication.run(LeaveManagementApplication.class, args);
    }
}
