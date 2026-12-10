package io.k9ops.integration.user;

import static org.assertj.core.api.Assertions.assertThat;

import io.k9ops.application.security.CurrentUser;
import io.k9ops.application.user.UserAdminService;
import io.k9ops.domain.identity.SessionState;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import io.k9ops.domain.shared.UuidV7;
import io.k9ops.integration.AbstractIntegrationTest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class LastAdminConcurrencyIT extends AbstractIntegrationTest {

    @Autowired
    UserAdminService userAdminService;

    @Test
    void concurrentDeactivationsCannotLeaveZeroActiveAdministrators() throws Exception {
        List<UUID> originallyActive = jdbcTemplate.queryForList(
                "SELECT id FROM users WHERE role = 'ADMIN' AND active = TRUE", UUID.class);
        UUID firstAdminId = originallyActive.get(0);
        try {
            jdbcTemplate.update("UPDATE users SET active = FALSE WHERE role = 'ADMIN' AND id <> ?",
                    firstAdminId);
            jdbcTemplate.update("UPDATE users SET active = TRUE WHERE id = ?", firstAdminId);

            User first = userRepository.findById(firstAdminId).orElseThrow();
            authenticate(first);

            DomainException sole = org.junit.jupiter.api.Assertions.assertThrows(DomainException.class,
                    () -> userAdminService.deactivate(first.id()));
            assertThat(sole.code()).isEqualTo(ErrorCodes.USER_LAST_ADMIN);

            User second = createAdmin("second-admin");
            ExecutorService executor = Executors.newFixedThreadPool(2);
            CountDownLatch start = new CountDownLatch(1);
            Future<Throwable> firstAttempt = executor.submit(() -> attempt(start, first));
            Future<Throwable> secondAttempt = executor.submit(() -> attempt(start, second));
            start.countDown();
            Throwable a = firstAttempt.get(30, TimeUnit.SECONDS);
            Throwable b = secondAttempt.get(30, TimeUnit.SECONDS);
            executor.shutdown();

            int refused = (isLastAdmin(a) ? 1 : 0) + (isLastAdmin(b) ? 1 : 0);
            int succeeded = (a == null ? 1 : 0) + (b == null ? 1 : 0);
            assertThat(succeeded).isEqualTo(1);
            assertThat(refused).isEqualTo(1);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM users WHERE role = 'ADMIN' AND active = TRUE", Long.class))
                    .isEqualTo(1L);
        } finally {
            for (UUID id : originallyActive) {
                jdbcTemplate.update("UPDATE users SET active = TRUE WHERE id = ?", id);
            }
            jdbcTemplate.update("UPDATE users SET active = TRUE WHERE role = 'ADMIN'");
        }
    }

    private Throwable attempt(CountDownLatch start, User admin) {
        try {
            start.await();
            authenticate(admin);
            userAdminService.deactivate(admin.id());
            return null;
        } catch (Throwable e) {
            return e;
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private boolean isLastAdmin(Throwable throwable) {
        return throwable instanceof DomainException domain
                && ErrorCodes.USER_LAST_ADMIN.equals(domain.code());
    }

    private void authenticate(User user) {
        CurrentUser principal = new CurrentUser(user.id(), user.email(), user.displayName(), user.role(),
                UUID.randomUUID(), SessionState.ACTIVE);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    private User createAdmin(String prefix) {
        Instant now = Instant.now();
        User admin = new User(UuidV7.generate(), prefix + "@k9ops.test", prefix, passwordHasher.hash("Admin-Password-123"),
                UserRole.ADMIN, false, null, null, null, false, now, true, now, now, 0);
        userRepository.insert(admin);
        return admin;
    }
}
