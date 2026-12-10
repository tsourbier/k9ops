package io.k9ops.performance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.integration.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/** Plan-level smoke check, not a specification acceptance criterion. */
class SmokePerformanceTest extends AbstractIntegrationTest {

    @Test
    void signInAndSessionValidationStayWithinAGenerousSmokeBudget() throws Exception {
        User user = createActiveUser("perf", UserRole.VIEWER, "Performance-Password-123");
        long start = System.nanoTime();
        Cookie cookie = loginAs(user.email(), "Performance-Password-123");
        long loginMillis = Duration.ofNanos(System.nanoTime() - start).toMillis();
        assertThat(cookie).isNotNull();
        assertThat(loginMillis).isLessThan(5_000);

        long validationStart = System.nanoTime();
        mockMvc.perform(get("/api/v1/auth/me").cookie(cookie)).andExpect(status().isOk());
        long validationMillis = Duration.ofNanos(System.nanoTime() - validationStart).toMillis();
        assertThat(validationMillis).isLessThan(2_000);
    }
}
