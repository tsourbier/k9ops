package io.k9ops.web.api;

import io.k9ops.application.audit.AuditService;
import io.k9ops.application.auth.AuthenticationResult;
import io.k9ops.application.auth.AuthenticationService;
import io.k9ops.application.auth.MfaEnrollmentStart;
import io.k9ops.application.auth.MfaResult;
import io.k9ops.application.auth.MfaService;
import io.k9ops.application.auth.PasswordChangeResult;
import io.k9ops.application.auth.PasswordService;
import io.k9ops.application.auth.SessionService;
import io.k9ops.application.policy.SystemPolicyService;
import io.k9ops.application.port.UserRepository;
import io.k9ops.application.security.ActorProvider;
import io.k9ops.application.security.CurrentUser;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.identity.SessionState;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserSession;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import io.k9ops.web.ClientAddressResolver;
import io.k9ops.web.SessionCookieFactory;
import io.k9ops.web.dto.AuthStateResponse;
import io.k9ops.web.dto.ChangePasswordRequest;
import io.k9ops.web.dto.CsrfTokenResponse;
import io.k9ops.web.dto.LoginRequest;
import io.k9ops.web.dto.LoginResponse;
import io.k9ops.web.dto.MeResponse;
import io.k9ops.web.dto.MfaEnrollmentStartResponse;
import io.k9ops.web.dto.MfaEnrollmentVerifyRequest;
import io.k9ops.web.dto.MfaVerifyRequest;
import io.k9ops.web.dto.SecurityWarningsDto;
import io.k9ops.web.dto.UserDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationService authenticationService;
    private final PasswordService passwordService;
    private final MfaService mfaService;
    private final SessionService sessionService;
    private final UserRepository userRepository;
    private final SystemPolicyService policyService;
    private final ActorProvider actorProvider;
    private final AuditService auditService;
    private final SessionCookieFactory cookieFactory;
    private final ClientAddressResolver addressResolver;

    public AuthController(AuthenticationService authenticationService, PasswordService passwordService,
            MfaService mfaService, SessionService sessionService, UserRepository userRepository,
            SystemPolicyService policyService, ActorProvider actorProvider, AuditService auditService,
            SessionCookieFactory cookieFactory, ClientAddressResolver addressResolver) {
        this.authenticationService = authenticationService;
        this.passwordService = passwordService;
        this.mfaService = mfaService;
        this.sessionService = sessionService;
        this.userRepository = userRepository;
        this.policyService = policyService;
        this.actorProvider = actorProvider;
        this.auditService = auditService;
        this.cookieFactory = cookieFactory;
        this.addressResolver = addressResolver;
    }

    @GetMapping("/csrf")
    public CsrfTokenResponse csrf(CsrfToken token) {
        return new CsrfTokenResponse(token.getToken());
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        AuthenticationResult result = authenticationService.authenticate(request.email(), request.password(),
                addressResolver.resolve(httpRequest), httpRequest.getHeader(HttpHeaders.USER_AGENT));
        HttpStatus status = result.state().isActive() ? HttpStatus.OK : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE,
                        cookieFactory.sessionCookie(result.rawToken(), cookieFactory.maxAge(result.state().isRestricted())).toString())
                .body(new LoginResponse(result.state(), UserDto.from(result.user()),
                        SecurityWarningsDto.from(policyService.loginWarnings())));
    }

    @PostMapping("/mfa/verify")
    public ResponseEntity<LoginResponse> verifyMfa(@Valid @RequestBody MfaVerifyRequest request) {
        MfaResult result = mfaService.verifyChallenge(request.code());
        CurrentUser actor = actorProvider.requireCurrent();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        cookieFactory.sessionCookie(result.rawToken(), cookieFactory.maxAge(false)).toString())
                .body(new LoginResponse(result.state(), UserDto.from(load(actor.id())),
                        SecurityWarningsDto.from(policyService.warnings())));
    }

    @PostMapping("/mfa/enroll/start")
    public MfaEnrollmentStartResponse startMfaEnrollment() {
        MfaEnrollmentStart start = mfaService.startEnrollment();
        return new MfaEnrollmentStartResponse(start.secret(), start.otpauthUri(), start.expiresAt());
    }

    @PostMapping("/mfa/enroll/verify")
    public ResponseEntity<LoginResponse> verifyMfaEnrollment(
            @Valid @RequestBody MfaEnrollmentVerifyRequest request) {
        MfaResult result = mfaService.verifyEnrollment(request.code());
        CurrentUser actor = actorProvider.requireCurrent();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        cookieFactory.sessionCookie(result.rawToken(), cookieFactory.maxAge(false)).toString())
                .body(new LoginResponse(result.state(), UserDto.from(load(actor.id())),
                        SecurityWarningsDto.from(policyService.warnings())));
    }

    @PostMapping("/password")
    public ResponseEntity<AuthStateResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        PasswordChangeResult result = passwordService.changePassword(request.currentPassword(),
                request.newPassword(), request.confirmPassword());
        CurrentUser actor = actorProvider.requireCurrent();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        cookieFactory.sessionCookie(result.rawToken(),
                                cookieFactory.maxAge(result.state().isRestricted())).toString())
                .body(new AuthStateResponse(result.state(), UserDto.from(load(actor.id())),
                        SecurityWarningsDto.from(policyService.warnings())));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        CurrentUser actor = actorProvider.requireCurrent();
        UserSession session = sessionService.findById(actor.sessionId())
                .orElseThrow(() -> new DomainException(ErrorCodes.SESSION_INVALID, "Session no longer exists"));
        if (!session.isRevoked()) {
            sessionService.revoke(session, io.k9ops.domain.identity.RevokeReason.LOGOUT);
            auditService.success(actor.auditActor(), AuditAction.SESSION_REVOKED, AuditEvent.TARGET_SESSION,
                    session.id().toString(), Map.of("reason", "LOGOUT"));
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.clearCookie().toString())
                .build();
    }

    @GetMapping("/me")
    public MeResponse me() {
        CurrentUser actor = actorProvider.requireCurrent();
        User user = load(actor.id());
        UserSession session = sessionService.findById(actor.sessionId()).orElse(null);
        Instant expiresAt = session == null ? null : session.absoluteExpiresAt();
        return new MeResponse(UserDto.from(user), actor.sessionState(), expiresAt,
                SecurityWarningsDto.from(policyService.warnings()));
    }

    private User load(java.util.UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new DomainException(ErrorCodes.SESSION_INVALID, "User no longer exists"));
    }
}
