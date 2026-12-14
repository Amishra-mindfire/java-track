package com.example.banking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the Smart Banking REST API.
 * <p>
 * {@code @SpringBootApplication} turns on component scanning for this package and every
 * sub-package (so every class in {@code controller}, {@code service}, {@code repository} and the
 * other layer packages is picked up), and auto-configuration (so adding a
 * starter to the pom is enough to get, for example, a configured connection pool).
 * {@code @ConfigurationPropertiesScan} registers the {@code @ConfigurationProperties} records.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class SmartBankingApplication {

    /**
     * Starts the embedded web server and the Spring application context.
     *
     * @param args command-line arguments, which can override any property, e.g. {@code --server.port=9090}
     */
    public static void main(String[] args) {
        SpringApplication.run(SmartBankingApplication.class, args);
    }
}
