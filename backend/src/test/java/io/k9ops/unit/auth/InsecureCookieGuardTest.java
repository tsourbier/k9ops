package io.k9ops.unit.auth;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.k9ops.config.InsecureCookieGuard;
import io.k9ops.config.K9OpsProperties;
import org.junit.jupiter.api.Test;

class InsecureCookieGuardTest {

    private K9OpsProperties properties(boolean secure, boolean allow) {
        K9OpsProperties properties = new K9OpsProperties();
        properties.getSecurity().setCookieSecure(secure);
        properties.getSecurity().setAllowInsecureCookies(allow);
        return properties;
    }

    @Test
    void permitsSecureCookiesEverywhere() {
        assertThatCode(() -> new InsecureCookieGuard(properties(true, false), "0.0.0.0"))
                .doesNotThrowAnyException();
    }

    @Test
    void refusesInsecureCookiesWithoutExplicitOptIn() {
        assertThatThrownBy(() -> new InsecureCookieGuard(properties(false, false), "127.0.0.1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("allow-insecure-cookies");
    }

    @Test
    void refusesInsecureCookiesOnANonLoopbackBind() {
        assertThatThrownBy(() -> new InsecureCookieGuard(properties(false, true), "0.0.0.0"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("loopback");
    }

    @Test
    void permitsInsecureCookiesOnlyOnLoopback() {
        assertThatCode(() -> new InsecureCookieGuard(properties(false, true), "127.0.0.1"))
                .doesNotThrowAnyException();
        assertThatCode(() -> new InsecureCookieGuard(properties(false, true), "::1"))
                .doesNotThrowAnyException();
    }
}
