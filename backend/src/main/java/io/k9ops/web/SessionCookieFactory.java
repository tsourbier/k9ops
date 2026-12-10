package io.k9ops.web;

import io.k9ops.config.K9OpsProperties;
import java.time.Duration;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Builds the session cookie with the mandated attributes and an explicit expiry. */
@Component
public class SessionCookieFactory {

    private final K9OpsProperties properties;

    public SessionCookieFactory(K9OpsProperties properties) {
        this.properties = properties;
    }

    public ResponseCookie sessionCookie(String token, Duration maxAge) {
        return ResponseCookie.from(properties.getSecurity().getCookieName(), token)
                .httpOnly(true)
                .secure(properties.getSecurity().isCookieSecure())
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build();
    }

    public ResponseCookie clearCookie() {
        return ResponseCookie.from(properties.getSecurity().getCookieName(), "")
                .httpOnly(true)
                .secure(properties.getSecurity().isCookieSecure())
                .sameSite("Strict")
                .path("/")
                .maxAge(Duration.ZERO)
                .build();
    }

    public Duration maxAge(boolean restricted) {
        return restricted
                ? Duration.ofMinutes(properties.getSecurity().getRestrictedSessionMinutes())
                : Duration.ofHours(properties.getSecurity().getSessionAbsoluteHours());
    }
}
