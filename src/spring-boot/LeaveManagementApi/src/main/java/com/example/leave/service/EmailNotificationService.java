package com.example.leave.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import com.example.leave.config.NotificationProperties;
import com.example.leave.event.LeaveDecidedEvent;

/**
 * Sends notifications by email.
 * <p>
 * In every environment the mail server is Mailpit, which catches the emails and shows them in a web
 * inbox instead of delivering them, so no real person ever receives one.
 */
@Service
public class EmailNotificationService implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final JavaMailSender mailSender;
    private final NotificationProperties properties;

    /**
     * @param mailSender sends the emails
     * @param properties the sender address
     */
    public EmailNotificationService(JavaMailSender mailSender, NotificationProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public void notifyLeaveDecided(LeaveDecidedEvent event) {
        String decision = event.status().name().toLowerCase(Locale.ROOT);
        String period = period(event.startDate(), event.endDate());

        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(properties.from());
        email.setTo(event.employeeEmail());
        email.setSubject("Your leave request was " + decision + ": " + period);
        email.setText(text(event, decision, period));
        mailSender.send(email);
        // The address is personal data, so only the request is logged.
        log.info("Email sent: leave request {} {}", event.requestId(), decision);
    }

    private static String text(LeaveDecidedEvent event, String decision, String period) {
        String comment = event.comment() == null ? "" : "\nComment: " + event.comment() + "\n";
        return """
                Hello %s,

                your leave request was %s by %s.

                Type: %s
                Period: %s
                Working days: %d
                %s
                Leave Management
                """.formatted(event.employeeName(), decision, event.decidedBy(), event.leaveType(), period,
                event.workingDays(), comment);
    }

    private static String period(LocalDate start, LocalDate end) {
        return start.equals(end) ? DATE.format(start) : DATE.format(start) + " to " + DATE.format(end);
    }
}
