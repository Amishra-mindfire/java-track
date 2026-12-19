package com.example.leave.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import java.net.ConnectException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.leave.entity.LeaveStatus;
import com.example.leave.logging.RequestLoggingFilter;

/**
 * Tests when and how the emails about decisions are sent: after the commit, on another thread, and
 * without any effect on the decision.
 */
@ExtendWith(OutputCaptureExtension.class)
class LeaveNotificationTest extends CommittedLeaveTest {

    private static final int WAIT_MS = 5000;

    @Autowired
    private TransactionTemplate transaction;

    @AfterEach
    void clearRequestId() {
        MDC.clear();
    }

    @Test
    void theDecisionDoesNotWaitForTheEmail() throws Exception {
        Long id = applyForAWeek();
        CountDownLatch mailServerAnswers = new CountDownLatch(1);
        CompletableFuture<String> senderThread = new CompletableFuture<>();
        CompletableFuture<String> senderRequestId = new CompletableFuture<>();
        doAnswer(call -> {
            senderThread.complete(Thread.currentThread().getName());
            senderRequestId.complete(String.valueOf(MDC.get(RequestLoggingFilter.REQUEST_ID_KEY)));
            mailServerAnswers.await(WAIT_MS, TimeUnit.MILLISECONDS);
            return null;
        }).when(mailSender).send(any(SimpleMailMessage.class));
        MDC.put(RequestLoggingFilter.REQUEST_ID_KEY, "request-42");

        // Returns although the mail server has not answered: the latch is still closed.
        assertThat(leaveService.approve(id, null, meera).status()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(mailServerAnswers.getCount()).isEqualTo(1);

        assertThat(senderThread.get(WAIT_MS, TimeUnit.MILLISECONDS)).startsWith("notify-");
        assertThat(senderRequestId.get(WAIT_MS, TimeUnit.MILLISECONDS)).isEqualTo("request-42");
        mailServerAnswers.countDown();
    }

    @Test
    void rejectionIsSentToTheEmployeeWithTheReason() {
        leaveService.reject(applyForAWeek(), "Release week", meera);

        ArgumentCaptor<SimpleMailMessage> email = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, timeout(WAIT_MS)).send(email.capture());
        assertThat(email.getValue().getTo()[0]).startsWith("asha");
        assertThat(email.getValue().getText()).contains("rejected by Meera Rao", "Release week");
    }

    @Test
    void nothingIsSentWhenTheDecisionIsRolledBack() {
        Long id = applyForAWeek();

        // The approval itself succeeds, but the surrounding transaction is undone before the commit.
        transaction.executeWithoutResult(status -> {
            leaveService.approve(id, null, meera);
            status.setRollbackOnly();
        });

        verify(mailSender, after(500).never()).send(any(SimpleMailMessage.class));
        assertThat(requestRepository.findById(id).orElseThrow().getStatus()).isEqualTo(LeaveStatus.PENDING);
    }

    @Test
    void applyingAndCancellingSendNothing() {
        leaveService.cancel(applyForAWeek(), asha);

        verify(mailSender, after(500).never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void theDecisionStandsWhenTheMailServerIsDown(CapturedOutput output) throws Exception {
        Long id = applyForAWeek();
        doThrow(new MailSendException("could not send to asha@example.com", new ConnectException("refused")))
                .when(mailSender).send(any(SimpleMailMessage.class));

        leaveService.approve(id, null, meera);

        String expected = "Notification for leave request " + id + " failed: ConnectException";
        for (int i = 0; i < WAIT_MS / 50 && !output.getAll().contains(expected); i++) {
            Thread.sleep(50);
        }
        assertThat(output).contains(expected).doesNotContain("asha@example.com");
        assertThat(requestRepository.findById(id).orElseThrow().getStatus()).isEqualTo(LeaveStatus.APPROVED);
    }
}
