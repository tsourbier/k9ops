package io.k9ops.unit.install;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;

import io.k9ops.application.install.InstallationService;
import io.k9ops.application.install.InstallationSettings;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@ExtendWith(MockitoExtension.class)
class InstallationServiceTest {

    @Mock io.k9ops.application.port.UserRepository userRepository;
    @Mock io.k9ops.application.port.PolicyRepository policyRepository;
    @Mock io.k9ops.application.port.HerdRepository herdRepository;
    @Mock io.k9ops.application.port.PasswordHasher passwordHasher;
    @Mock io.k9ops.application.audit.AuditService auditService;
    @Mock io.k9ops.application.port.ClockProvider clockProvider;
    @Mock NamedParameterJdbcTemplate jdbc;
    @Mock PlatformTransactionManager transactionManager;

    private InstallationService service;

    @BeforeEach
    void setUp() {
        service = new InstallationService(userRepository, policyRepository, herdRepository, passwordHasher,
                auditService, clockProvider, jdbc, transactionManager, new InstallationSettings(1L));
    }

    @Test
    void rejectsAnInvalidEmailBeforeOpeningATransaction() {
        assertThatThrownBy(() -> service.install("not-an-email", "Admin", "Valid-Password-123"))
                .isInstanceOf(DomainException.class)
                .extracting(e -> ((DomainException) e).code())
                .isEqualTo(ErrorCodes.VALIDATION_FAILED);
        verifyNoInteractions(jdbc, userRepository, policyRepository, herdRepository);
    }

    @Test
    void rejectsAShortPasswordBeforeOpeningATransaction() {
        assertThatThrownBy(() -> service.install("admin@example.com", "Admin", "short"))
                .isInstanceOf(DomainException.class)
                .extracting(e -> ((DomainException) e).code())
                .isEqualTo(ErrorCodes.VALIDATION_FAILED);
        verifyNoInteractions(jdbc, userRepository, policyRepository, herdRepository);
    }

    @Test
    void rejectsAnEmptyDisplayName() {
        assertThatThrownBy(() -> service.install("admin@example.com", "  ", "Valid-Password-123"))
                .isInstanceOf(DomainException.class);
        verifyNoInteractions(jdbc);
    }
}
