package io.k9ops.config;

import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Fails fast when insecure cookies are requested outside the explicitly enabled,
 * loopback-bound development profile.
 */
@Component
public class InsecureCookieGuard {

    public InsecureCookieGuard(K9OpsProperties properties,
            @Value("${server.address:0.0.0.0}") String bindAddress) {
        K9OpsProperties.Security security = properties.getSecurity();
        if (security.isCookieSecure()) {
            return;
        }
        if (!security.isAllowInsecureCookies()) {
            throw new IllegalStateException(
                    "Refusing to start: k9ops.security.cookie-secure=false requires "
                            + "k9ops.security.allow-insecure-cookies=true and a loopback bind address");
        }
        if (!isLoopback(bindAddress)) {
            throw new IllegalStateException(
                    "Refusing to start: insecure cookies are only permitted when server.address is loopback, "
                            + "but it is " + bindAddress);
        }
    }

    static boolean isLoopback(String address) {
        if (address == null) {
            return false;
        }
        String normalized = address.trim().toLowerCase(Locale.ROOT);
        return normalized.equals("127.0.0.1")
                || normalized.equals("::1")
                || normalized.equals("localhost")
                || normalized.startsWith("127.");
    }
}
