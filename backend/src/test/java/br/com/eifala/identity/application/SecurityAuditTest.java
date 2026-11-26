package br.com.eifala.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import br.com.eifala.identity.application.port.SecurityAuditLog;
import br.com.eifala.identity.domain.SecurityEvent;
import br.com.eifala.identity.domain.SecurityEventReason;
import br.com.eifala.identity.domain.SecurityEventType;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SecurityAuditTest {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");

    private final List<SecurityEvent> stored = new ArrayList<>();
    private final SecurityAuditLog log = new SecurityAuditLog() {
        @Override
        public void append(SecurityEvent event) {
            stored.add(event);
        }

        @Override
        public int deleteOccurredBefore(Instant threshold) {
            return 0;
        }
    };
    private final MutableClock clock = new MutableClock(T0);

    @Test
    void storesEventsWithTheCurrentInstant() {
        SecurityAudit audit = new SecurityAudit(log, clock, 10);
        UUID user = UUID.randomUUID();

        audit.loginSucceeded(user);

        assertThat(stored).singleElement().satisfies(event -> {
            assertThat(event.type()).isEqualTo(SecurityEventType.LOGIN_SUCCEEDED);
            assertThat(event.userId()).isEqualTo(user);
            assertThat(event.occurredAt()).isEqualTo(T0);
        });
    }

    @Test
    void failedLoginsAreBudgetedPerMinuteSoAbuseCannotGrowTheTrailWithoutLimit() {
        SecurityAudit audit = new SecurityAudit(log, clock, 3);

        for (int i = 0; i < 10; i++) {
            audit.loginFailed(null, SecurityEventReason.UNKNOWN_ACCOUNT);
        }
        assertThat(stored).hasSize(3);

        clock.set(T0.plusSeconds(60));
        audit.loginFailed(null, SecurityEventReason.UNKNOWN_ACCOUNT);
        assertThat(stored).hasSize(4);
    }

    @Test
    void otherEventsAreNeverBudgeted() {
        SecurityAudit audit = new SecurityAudit(log, clock, 1);
        UUID user = UUID.randomUUID();
        audit.loginFailed(null, SecurityEventReason.UNKNOWN_ACCOUNT);
        audit.loginFailed(null, SecurityEventReason.UNKNOWN_ACCOUNT);

        audit.loginSucceeded(user);
        audit.logout(user);
        audit.sessionInvalidated(user, SecurityEventReason.USER_INACTIVE);

        assertThat(stored).extracting(SecurityEvent::type).containsExactly(SecurityEventType.LOGIN_FAILED,
                SecurityEventType.LOGIN_SUCCEEDED, SecurityEventType.LOGOUT, SecurityEventType.SESSION_INVALIDATED);
    }

    @Test
    void auditFailuresNeverBreakTheAuditedOperation() {
        SecurityAuditLog failing = new SecurityAuditLog() {
            @Override
            public void append(SecurityEvent event) {
                throw new IllegalStateException("database unavailable");
            }

            @Override
            public int deleteOccurredBefore(Instant threshold) {
                return 0;
            }
        };
        SecurityAudit audit = new SecurityAudit(failing, clock, 5);

        assertThatCode(() -> audit.logout(UUID.randomUUID())).doesNotThrowAnyException();
    }

    static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void set(Instant instant) {
            this.now = instant;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
