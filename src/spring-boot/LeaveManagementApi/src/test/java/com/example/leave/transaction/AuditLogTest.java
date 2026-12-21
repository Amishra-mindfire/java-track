package com.example.leave.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.example.leave.exception.ForbiddenException;

/**
 * Tests the audit log on the real services, with real commits.
 */
@ExtendWith(OutputCaptureExtension.class)
class AuditLogTest extends CommittedLeaveTest {

    @Test
    void theWholeWorkflowIsAuditedWithIdsOnly(CapturedOutput output) {
        Long id = applyForAWeek();
        assertThatThrownBy(() -> leaveService.approve(id, null, asha)).isInstanceOf(ForbiddenException.class);
        leaveService.approve(id, "Enjoy", meera);

        assertThat(output)
                .contains("AUDIT")
                .contains("action=APPLY_LEAVE target=" + id + " actor=" + asha.employeeId() + " outcome=SUCCESS")
                .contains("action=APPROVE_LEAVE target=" + id + " actor=" + asha.employeeId()
                        + " outcome=REFUSED reason=ForbiddenException")
                .contains("action=APPROVE_LEAVE target=" + id + " actor=" + meera.employeeId() + " outcome=SUCCESS")
                .doesNotContain("Enjoy");
    }

    @Test
    void readingIsNotAudited(CapturedOutput output) {
        Long id = applyForAWeek();
        leaveService.get(id, asha);

        assertThat(output.getAll().split("action=").length - 1).isEqualTo(1);
    }
}
