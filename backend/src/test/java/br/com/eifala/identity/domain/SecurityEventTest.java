package br.com.eifala.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SecurityEventTest {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final UUID USER = UUID.randomUUID();
    private static final UUID WORKSPACE = UUID.randomUUID();

    @Test
    void failedLoginOfUnknownAccountHasNoUser() {
        SecurityEvent event = new SecurityEvent(UUID.randomUUID(), SecurityEventType.LOGIN_FAILED, null, null,
                SecurityEventReason.UNKNOWN_ACCOUNT, T0);

        assertThat(event.user()).isEmpty();
    }

    @Test
    void everyOtherEventRequiresAKnownUser() {
        assertThatThrownBy(() -> new SecurityEvent(UUID.randomUUID(), SecurityEventType.LOGOUT, null, null, null, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("userId is required for LOGOUT");
    }

    @Test
    void failuresRequireAReasonAndSuccessesRejectOne() {
        assertThatThrownBy(() -> new SecurityEvent(UUID.randomUUID(), SecurityEventType.LOGIN_FAILED, USER, null,
                null, T0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SecurityEvent(UUID.randomUUID(), SecurityEventType.LOGIN_SUCCEEDED, USER, null,
                SecurityEventReason.BAD_CREDENTIALS, T0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void workspaceEventsRequireTheWorkspace() {
        assertThatThrownBy(() -> new SecurityEvent(UUID.randomUUID(), SecurityEventType.WORKSPACE_SELECTED, USER,
                null, null, T0)).hasMessage("workspaceId is required for WORKSPACE_SELECTED");
        assertThat(new SecurityEvent(UUID.randomUUID(), SecurityEventType.WORKSPACE_ACCESS_DENIED, USER, WORKSPACE,
                SecurityEventReason.NO_MEMBERSHIP, T0).workspaceId()).isEqualTo(WORKSPACE);
    }
}
