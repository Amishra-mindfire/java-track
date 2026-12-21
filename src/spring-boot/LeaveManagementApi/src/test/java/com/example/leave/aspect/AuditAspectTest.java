package com.example.leave.aspect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.example.leave.entity.Role;
import com.example.leave.exception.ForbiddenException;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.service.SampleService;

/**
 * Tests the lines {@link AuditAspect} writes, using a stand-in service with audited methods.
 */
@ExtendWith(OutputCaptureExtension.class)
class AuditAspectTest {

    private static final AuthenticatedUser MEERA = new AuthenticatedUser(7L, Role.MANAGER);

    private final SampleService service = proxy();

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void successNamesTheActionTargetAndActor(CapturedOutput output) {
        service.approve(30L, MEERA);

        assertThat(output).contains("action=APPROVE_LEAVE target=30 actor=7 outcome=SUCCESS");
    }

    @Test
    void aRefusalIsRecordedWithItsReasonAndStillThrown(CapturedOutput output) {
        assertThatThrownBy(() -> service.refuse(30L, MEERA)).isInstanceOf(ForbiddenException.class);

        assertThat(output).contains("action=CANCEL_LEAVE target=30 actor=7 outcome=REFUSED reason=ForbiddenException");
    }

    @Test
    void aNewObjectIsTheTargetAndTheTokenGivesTheActor(CapturedOutput output) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("3", null, List.of()));

        service.create();

        assertThat(output).contains("action=CREATE_EMPLOYEE target=42 actor=3 outcome=SUCCESS")
                .doesNotContain("asha@example.com");
    }

    @Test
    void withoutAUserTheApplicationIsTheActor(CapturedOutput output) {
        service.create();

        assertThat(output).contains("actor=system");
    }

    @Test
    void methodsWithoutTheAnnotationAreNotAudited(CapturedOutput output) {
        service.greet("Asha");

        assertThat(output).doesNotContain("action=");
    }

    private static SampleService proxy() {
        AspectJProxyFactory factory = new AspectJProxyFactory(new SampleService());
        factory.addAspect(new AuditAspect());
        return factory.getProxy();
    }
}
