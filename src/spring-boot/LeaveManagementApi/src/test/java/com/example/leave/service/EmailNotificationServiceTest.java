package com.example.leave.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import com.example.leave.config.NotificationProperties;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;
import com.example.leave.event.LeaveDecidedEvent;

/**
 * Tests the content of the emails from {@link EmailNotificationService}. The mail sender is a mock, so
 * nothing is sent.
 */
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class EmailNotificationServiceTest {

    private static final LocalDate MONDAY = LocalDate.of(2027, 3, 8);

    @Mock
    private JavaMailSender mailSender;

    @Spy
    private NotificationProperties properties = new NotificationProperties("no-reply@example.com");

    @InjectMocks
    private EmailNotificationService service;

    @Captor
    private ArgumentCaptor<SimpleMailMessage> email;

    @Test
    void approvalEmailHasAllDetails() {
        service.notifyLeaveDecided(event(LeaveStatus.APPROVED, MONDAY.plusDays(4), 5, null));

        verify(mailSender).send(email.capture());
        assertThat(email.getValue().getFrom()).isEqualTo("no-reply@example.com");
        assertThat(email.getValue().getTo()).containsExactly("asha@example.com");
        assertThat(email.getValue().getSubject())
                .isEqualTo("Your leave request was approved: 8 Mar 2027 to 12 Mar 2027");
        assertThat(email.getValue().getText())
                .contains("Hello Asha", "approved by Meera Iyer", "Type: CASUAL", "Working days: 5")
                .doesNotContain("Comment", "null");
    }

    @Test
    void rejectionEmailGivesTheReasonAndASingleDay() {
        service.notifyLeaveDecided(event(LeaveStatus.REJECTED, MONDAY, 1, "Release week, 100% needed"));

        verify(mailSender).send(email.capture());
        assertThat(email.getValue().getSubject()).isEqualTo("Your leave request was rejected: 8 Mar 2027");
        assertThat(email.getValue().getText()).contains("Comment: Release week, 100% needed");
    }

    @Test
    void theAddressIsNotLogged(CapturedOutput output) {
        service.notifyLeaveDecided(event(LeaveStatus.APPROVED, MONDAY, 1, null));

        assertThat(output).contains("leave request 30 approved").doesNotContain("asha@example.com");
    }

    private static LeaveDecidedEvent event(LeaveStatus status, LocalDate end, int days, String comment) {
        return new LeaveDecidedEvent(30L, "asha@example.com", "Asha", LeaveType.CASUAL, MONDAY, end, days, status,
                "Meera Iyer", comment);
    }
}
