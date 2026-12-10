package io.k9ops.application.auth;

import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.LoginAttemptRepository;
import io.k9ops.domain.identity.LoginAttempt;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import io.k9ops.domain.shared.UuidV7;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

/** Five failures in fifteen minutes for a subject or source cause a fifteen-minute refusal. */
@Service
public class LoginThrottleService {

    public static final int MAX_FAILURES = 5;
    public static final Duration WINDOW = Duration.ofMinutes(15);
    public static final long REFUSAL_SECONDS = 900L;

    private final LoginAttemptRepository repository;
    private final ClockProvider clock;

    public LoginThrottleService(LoginAttemptRepository repository, ClockProvider clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public void requireAllowed(String subjectHash, String sourceHash) {
        Instant since = clock.now().minus(WINDOW);
        long subjectFailures = repository.countFailuresBySubject(subjectHash, since);
        long sourceFailures = repository.countFailuresBySource(sourceHash, since);
        if (subjectFailures >= MAX_FAILURES || sourceFailures >= MAX_FAILURES) {
            throw new DomainException(ErrorCodes.AUTH_THROTTLED,
                    "Too many failed sign-in attempts. Try again later.", REFUSAL_SECONDS);
        }
    }

    public void record(String subjectHash, String sourceHash, boolean successful) {
        Instant now = clock.now();
        repository.insert(new LoginAttempt(UuidV7.generate(), subjectHash, sourceHash, now, successful));
        if (successful) {
            repository.deleteBySubjectSince(subjectHash, now.minus(WINDOW));
        }
    }

    public int unlock(String normalizedEmail) {
        return repository.deleteSubject(subjectHash(normalizedEmail));
    }

    public int purgeOlderThan(Duration retention) {
        return repository.deleteOlderThan(clock.now().minus(retention));
    }

    public String subjectHash(String normalizedEmail) {
        return sha256(normalizedEmail == null ? "" : normalizedEmail);
    }

    public String sourceHash(String sourceAddress) {
        return sha256(sourceAddress == null || sourceAddress.isBlank() ? "unknown" : sourceAddress);
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
