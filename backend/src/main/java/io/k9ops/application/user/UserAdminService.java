package io.k9ops.application.user;

import io.k9ops.application.PageResult;
import io.k9ops.application.audit.AuditService;
import io.k9ops.application.auth.MfaService;
import io.k9ops.application.auth.SessionService;
import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.PasswordHasher;
import io.k9ops.application.port.UserRepository;
import io.k9ops.application.security.ActorProvider;
import io.k9ops.application.security.CurrentUser;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.identity.DisplayName;
import io.k9ops.domain.identity.EmailAddress;
import io.k9ops.domain.identity.PasswordPolicy;
import io.k9ops.domain.identity.RevokeReason;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import io.k9ops.domain.shared.NotFoundException;
import io.k9ops.domain.shared.UuidV7;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Administrator-only user lifecycle. Users are deactivated, never deleted. */
@Service
public class UserAdminService {

    private final UserRepository userRepository;
    private final SessionService sessionService;
    private final PasswordHasher passwordHasher;
    private final TemporaryPasswordGenerator temporaryPasswordGenerator;
    private final LastAdminGuard lastAdminGuard;
    private final SelfChangeGuard selfChangeGuard;
    private final MfaService mfaService;
    private final AuditService auditService;
    private final ActorProvider actorProvider;
    private final ClockProvider clock;

    public UserAdminService(UserRepository userRepository, SessionService sessionService,
            PasswordHasher passwordHasher, TemporaryPasswordGenerator temporaryPasswordGenerator,
            LastAdminGuard lastAdminGuard, SelfChangeGuard selfChangeGuard, MfaService mfaService,
            AuditService auditService, ActorProvider actorProvider, ClockProvider clock) {
        this.userRepository = userRepository;
        this.sessionService = sessionService;
        this.passwordHasher = passwordHasher;
        this.temporaryPasswordGenerator = temporaryPasswordGenerator;
        this.lastAdminGuard = lastAdminGuard;
        this.selfChangeGuard = selfChangeGuard;
        this.mfaService = mfaService;
        this.auditService = auditService;
        this.actorProvider = actorProvider;
        this.clock = clock;
    }

    public PageResult<User> list(String search, UserRole role, Boolean active, String sort, int page, int size) {
        requireAdmin("user-list");
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        UserRepository.UserQuery query = new UserRepository.UserQuery(search, role, active,
                sort == null || sort.isBlank() ? "email" : sort, safePage, safeSize);
        return new PageResult<>(userRepository.findPage(query), safePage, safeSize, userRepository.count(query));
    }

    public User get(UUID id) {
        requireAdmin("user-get");
        return load(id);
    }

    @Transactional
    public UserCreated create(String email, String displayName, UserRole role) {
        CurrentUser actor = requireAdmin("user-create");
        EmailAddress address = EmailAddress.of(email);
        DisplayName name = DisplayName.of(displayName);
        if (role == null) {
            throw new DomainException(ErrorCodes.VALIDATION_FAILED, "Role is required");
        }
        String temporaryPassword = temporaryPasswordGenerator.generate();
        Instant now = clock.now();
        User user = new User(UuidV7.generate(), address.value(), name.value(),
                passwordHasher.hash(temporaryPassword), role, false, null, null, null, true, now, true,
                now, now, 0);
        try {
            userRepository.insert(user);
        } catch (DuplicateKeyException e) {
            throw new DomainException(ErrorCodes.USER_EMAIL_CONFLICT, "A user with this email already exists");
        }
        auditService.success(actor.auditActor(), AuditAction.USER_CREATED, AuditEvent.TARGET_USER,
                user.id().toString(), Map.of("role", role.name()));
        return new UserCreated(user, temporaryPassword);
    }

    @Transactional
    public User update(UUID id, String email, String displayName, UserRole role, int version) {
        CurrentUser actor = requireAdmin("user-update");
        User target = load(id);
        if (target.version() != version) {
            throw new DomainException(ErrorCodes.USER_VERSION_CONFLICT, "The user was changed by another request");
        }
        UserRole newRole = role == null ? target.role() : role;
        selfChangeGuard.checkRoleChange(actor, id, target.role(), newRole);
        String newEmail = target.email();
        if (email != null) {
            newEmail = EmailAddress.of(email).value();
        }
        String newDisplayName = target.displayName();
        if (displayName != null) {
            newDisplayName = DisplayName.of(displayName).value();
        }
        lastAdminGuard.ensureNotLastAdmin(target, newRole, target.active());
        Instant now = clock.now();
        User updated = target.withProfile(newEmail, newDisplayName, now).withRole(newRole, now);
        try {
            if (!userRepository.update(updated)) {
                throw new DomainException(ErrorCodes.USER_VERSION_CONFLICT, "The user was changed by another request");
            }
        } catch (DuplicateKeyException e) {
            throw new DomainException(ErrorCodes.USER_EMAIL_CONFLICT, "A user with this email already exists");
        }
        if (!newEmail.equals(target.email())) {
            sessionService.revokeAllForUser(id, RevokeReason.ADMIN_REVOKED, null);
        }
        boolean roleChanged = newRole != target.role();
        auditService.success(actor.auditActor(), AuditAction.USER_UPDATED, AuditEvent.TARGET_USER, id.toString(),
                Map.of("changed", roleChanged ? "email,displayName,role" : "profile"));
        if (roleChanged) {
            auditService.success(actor.auditActor(), AuditAction.USER_ROLE_CHANGED, AuditEvent.TARGET_USER,
                    id.toString(), Map.of("previousRole", target.role().name(), "newRole", newRole.name()));
        }
        return load(id);
    }

    @Transactional
    public User deactivate(UUID id) {
        CurrentUser actor = requireAdmin("user-deactivate");
        User target = load(id);
        lastAdminGuard.ensureNotLastAdmin(target, target.role(), false);
        Instant now = clock.now();
        if (!userRepository.update(target.withActive(false, now))) {
            throw new DomainException(ErrorCodes.USER_VERSION_CONFLICT, "The user was changed by another request");
        }
        sessionService.revokeAllForUser(id, RevokeReason.DEACTIVATED, null);
        auditService.success(actor.auditActor(), AuditAction.USER_DEACTIVATED, AuditEvent.TARGET_USER, id.toString(),
                Map.of("role", target.role().name()));
        return load(id);
    }

    @Transactional
    public User reactivate(UUID id) {
        CurrentUser actor = requireAdmin("user-reactivate");
        selfChangeGuard.checkSelfReactivation(actor, id);
        User target = load(id);
        Instant now = clock.now();
        if (!userRepository.update(target.withActive(true, now))) {
            throw new DomainException(ErrorCodes.USER_VERSION_CONFLICT, "The user was changed by another request");
        }
        auditService.success(actor.auditActor(), AuditAction.USER_REACTIVATED, AuditEvent.TARGET_USER, id.toString(),
                Map.of("role", target.role().name()));
        return load(id);
    }

    @Transactional
    public PasswordReset resetPassword(UUID id) {
        CurrentUser actor = requireAdmin("user-password-reset");
        User target = load(id);
        String temporaryPassword = temporaryPasswordGenerator.generate();
        Instant now = clock.now();
        User updated = target.withPassword(passwordHasher.hash(temporaryPassword), true, now);
        if (!userRepository.update(updated)) {
            throw new DomainException(ErrorCodes.USER_VERSION_CONFLICT, "The user was changed by another request");
        }
        sessionService.revokeAllForUser(id, RevokeReason.PASSWORD_RESET, null);
        auditService.success(actor.auditActor(), AuditAction.USER_PASSWORD_RESET, AuditEvent.TARGET_USER,
                id.toString(), Map.of("channel", "web"));
        return new PasswordReset(load(id), temporaryPassword);
    }

    @Transactional
    public void resetMfa(UUID id) {
        CurrentUser actor = requireAdmin("user-mfa-reset");
        load(id);
        mfaService.reset(id, actor.auditActor(), "web");
    }

    private CurrentUser requireAdmin(String operation) {
        CurrentUser actor = actorProvider.requireCurrent();
        if (!actor.isAdmin()) {
            auditService.denied(actor.auditActor(), AuditAction.AUTHZ_DENIED, "USER", null,
                    Map.of("operation", operation));
            throw new DomainException(ErrorCodes.AUTH_FORBIDDEN, "Administrator role is required");
        }
        return actor;
    }

    private User load(UUID id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
    }

    public record UserCreated(User user, String temporaryPassword) {
    }

    public record PasswordReset(User user, String temporaryPassword) {
    }

    public record UserUpdate(String email, String displayName, UserRole role, int version) {
    }
}
