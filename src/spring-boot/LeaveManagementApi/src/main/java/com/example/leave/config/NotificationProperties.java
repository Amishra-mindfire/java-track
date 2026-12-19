package com.example.leave.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Settings for notification emails, from {@code app.notifications.*}. The mail server itself is
 * configured with Spring's {@code spring.mail.*}.
 *
 * @param from sender address shown in the emails
 */
@Validated
@ConfigurationProperties(prefix = "app.notifications")
public record NotificationProperties(@NotBlank @Email String from) {
}
