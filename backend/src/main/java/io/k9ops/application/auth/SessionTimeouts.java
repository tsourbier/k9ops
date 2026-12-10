package io.k9ops.application.auth;

import java.time.Duration;

public record SessionTimeouts(Duration idle, Duration absolute, Duration restricted) {
}
