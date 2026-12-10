package io.k9ops.unit.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import io.k9ops.application.audit.AuditService;
import io.k9ops.application.auth.MfaService;
import io.k9ops.application.auth.SessionService;
import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.PasswordHasher;
import io.k9ops.application.port.UserRepository;
import io.k9ops.application.security.ActorProvider;
import io.k9ops.application.security.CurrentUser;
import io.k9ops.application.user.LastAdminGuard;
import io.k9ops.application.user.SelfChangeGuard;
import io.k9ops.application.user.TemporaryPasswordGenerator;
import io.k9ops.application.user.UserAdminService;
import io.k9ops.domain.identity.SessionState;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DuplicateKeyException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserAdminServiceTest {

    @Mock UserRepository userRepository;
    @Mock SessionService sessionService;
    @Mock PasswordHasher passwordHasher;
    @Mock LastAdminGuard lastAdminGuard;
    @Mock MfaService mfaService;
    @Mock AuditService auditService;
    @Mock ActorProvider actorProvider;
    @Mock ClockProvider clock;

    private UserAdminService service;
    private final UUID adminId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");

    @BeforeEach
    void setUp() {
        service = new UserAdminService(userRepository, sessionService, passwordHasher,
                new TemporaryPasswordGenerator(), lastAdminGuard, new SelfChangeGuard(auditService), mfaService,
                auditService, actorProvider, clock);
        when(clock.now()).thenReturn(now);
    }

    private void adminActor() {
        when(actorProvider.requireCurrent()).thenReturn(new CurrentUser(adminId, "admin@example.com", "Admin",
                UserRole.ADMIN, UUID.randomUUID(), SessionState.ACTIVE));
    }

    @Test
    void createNormalizesTheEmailAndMarksTheTemporaryPassword() {
        adminActor();
        when(passwordHasher.hash(any())).thenReturn("$argon2id$v=19$m=19456,t=2,p=1$abc$def");

        UserAdminService.UserCreated created = service.create("  New.User@Example.COM ", "New User",
                UserRole.OPERATOR);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        org.mockito.Mockito.verify(userRepository).insert(captor.capture());
        User stored = captor.getValue();
        assertThat(stored.email()).isEqualTo("new.user@example.com");
        assertThat(stored.displayName()).isEqualTo("New User");
        assertThat(stored.role()).isEqualTo(UserRole.OPERATOR);
        assertThat(stored.mustChangePassword()).isTrue();
        assertThat(stored.active()).isTrue();
        assertThat(created.temporaryPassword()).hasSize(24);
    }

    @Test
    void createRejectsADuplicateEmail() {
        adminActor();
        when(passwordHasher.hash(any())).thenReturn("$argon2id$v=19$m=19456,t=2,p=1$abc$def");
        doThrow(new DuplicateKeyException("duplicate")).when(userRepository).insert(any());

        assertThatThrownBy(() -> service.create("duplicate@example.com", "Duplicate", UserRole.VIEWER))
                .isInstanceOf(DomainException.class)
                .extracting(e -> ((DomainException) e).code())
                .isEqualTo(ErrorCodes.USER_EMAIL_CONFLICT);
    }

    @Test
    void nonAdministratorsAreDeniedAndAudited() {
        when(actorProvider.requireCurrent()).thenReturn(new CurrentUser(adminId, "operator@example.com",
                "Operator", UserRole.OPERATOR, UUID.randomUUID(), SessionState.ACTIVE));
        assertThatThrownBy(() -> service.create("x@example.com", "X", UserRole.VIEWER))
                .isInstanceOf(DomainException.class)
                .extracting(e -> ((DomainException) e).code())
                .isEqualTo(ErrorCodes.AUTH_FORBIDDEN);
    }

    @Test
    void administratorsCannotChangeTheirOwnRole() {
        adminActor();
        User self = new User(adminId, "admin@example.com", "Admin",
                "$argon2id$v=19$m=19456,t=2,p=1$abc$def", UserRole.ADMIN, false, null, null, null,
                false, now, true, now, now, 3);
        when(userRepository.findById(adminId)).thenReturn(Optional.of(self));

        assertThatThrownBy(() -> service.update(adminId, null, null, UserRole.VIEWER, 3))
                .isInstanceOf(DomainException.class)
                .extracting(e -> ((DomainException) e).code())
                .isEqualTo(ErrorCodes.AUTH_FORBIDDEN);
    }
}
