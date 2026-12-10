package io.k9ops.application.auth;

import java.util.UUID;
import org.springframework.stereotype.Component;

/** Canonical secrets-provider paths for TOTP material. */
@Component
public class MfaSecretPaths {

    public String forUser(UUID userId) {
        return "users/" + userId + "/mfa/totp";
    }
}
