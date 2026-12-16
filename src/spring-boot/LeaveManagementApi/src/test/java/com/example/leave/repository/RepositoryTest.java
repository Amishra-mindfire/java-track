package com.example.leave.repository;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.example.leave.config.AppProperties;
import com.example.leave.config.ClockConfig;
import com.example.leave.config.JpaConfig;

/**
 * Setup shared by all repository tests.
 * <p>
 * {@code @DataJpaTest} starts only the database part of the application and rolls every test back,
 * so tests cannot affect each other. The repositories are real, not mocks, because what needs
 * testing is whether their queries and the table constraints work. The imported configuration fills
 * in the timestamps, as in the running application.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@DataJpaTest
@ActiveProfiles("test")
@Import({JpaConfig.class, ClockConfig.class})
@EnableConfigurationProperties(AppProperties.class)
@interface RepositoryTest {
}
