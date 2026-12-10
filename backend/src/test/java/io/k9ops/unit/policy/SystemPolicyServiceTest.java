package io.k9ops.unit.policy;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import io.k9ops.application.audit.AuditService;
import io.k9ops.application.policy.SettingsUpdate;
import io.k9ops.application.policy.SystemPolicyService;
import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.PolicyRepository;
import io.k9ops.application.security.ActorProvider;
import io.k9ops.application.security.CurrentUser;
import io.k9ops.domain.identity.SessionState;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.policy.SystemPolicy;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SystemPolicyServiceTest {

    @Mock PolicyRepository policyRepository;
    @Mock AuditService auditService;
    @Mock ActorProvider actorProvider;
    @Mock ClockProvider clock;

    private SystemPolicyService service;
    private final UUID adminId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");

    @BeforeEach
    void setUp() {
        when(actorProvider.requireCurrent()).thenReturn(
                new CurrentUser(adminId, "admin@example.com", "Admin", UserRole.ADMIN, UUID.randomUUID(),
                        SessionState.ACTIVE));
        service = new SystemPolicyService(policyRepository, auditService, actorProvider, clock);
    }

    private SystemPolicy policy(int version) {
        return new SystemPolicy((short) 1, false, true, 365, 30, 86400, 90, 604800, 7,
                null, null, now, adminId, now, version);
    }

    @Test
    void rejectsOutOfRangeValues() {
        when(policyRepository.find()).thenReturn(Optional.of(policy(0)));
        SettingsUpdate update = new SettingsUpdate(null, 0, null, null, null, null, null, null, false, 0);
        assertThatThrownBy(() -> service.update(update))
                .isInstanceOf(DomainException.class)
                .extracting(e -> ((DomainException) e).code())
                .isEqualTo(ErrorCodes.POLICY_INVALID);
    }

    @Test
    void rejectsAStaleVersion() {
        when(policyRepository.find()).thenReturn(Optional.of(policy(2)));
        SettingsUpdate update = new SettingsUpdate(null, 100, null, null, null, null, null, null, false, 1);
        assertThatThrownBy(() -> service.update(update))
                .isInstanceOf(DomainException.class)
                .extracting(e -> ((DomainException) e).code())
                .isEqualTo(ErrorCodes.POLICY_VERSION_CONFLICT);
    }

    @Test
    void requiresExplicitConfirmationToEnableSingleOperatorMode() {
        when(policyRepository.find()).thenReturn(Optional.of(policy(0)));
        assertThatThrownBy(() -> service.setSingleOperatorMode(true, "yes", 0))
                .isInstanceOf(DomainException.class)
                .extracting(e -> ((DomainException) e).code())
                .isEqualTo(ErrorCodes.POLICY_CONFIRMATION_REQUIRED);
    }
}
