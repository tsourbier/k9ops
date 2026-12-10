package io.k9ops.unit.auth;

import static org.assertj.core.api.Assertions.assertThat;

import io.k9ops.config.K9OpsProperties;
import io.k9ops.web.SessionCookieFactory;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class SessionCookieFactoryTest {

    @Test
    void productionCookiesAreHttpOnlySecureStrictAndScoped() {
        K9OpsProperties properties = new K9OpsProperties();
        SessionCookieFactory factory = new SessionCookieFactory(properties);
        String cookie = factory.sessionCookie("token", Duration.ofHours(12)).toString();
        assertThat(cookie).contains("HttpOnly").contains("Secure").contains("SameSite=Strict")
                .contains("Path=/").contains("Max-Age=43200");
    }

    @Test
    void theLoopbackDevelopmentExceptionOmitsSecureOnlyWhenEnabled() {
        K9OpsProperties properties = new K9OpsProperties();
        properties.getSecurity().setCookieSecure(false);
        properties.getSecurity().setAllowInsecureCookies(true);
        SessionCookieFactory factory = new SessionCookieFactory(properties);
        assertThat(factory.sessionCookie("token", Duration.ofMinutes(5)).toString())
                .doesNotContain("Secure").contains("HttpOnly").contains("SameSite=Strict");
    }

    @Test
    void theClearCookieExpiresImmediately() {
        SessionCookieFactory factory = new SessionCookieFactory(new K9OpsProperties());
        assertThat(factory.clearCookie().toString()).contains("Max-Age=0");
    }
}
