package io.k9ops.application.port;

import java.time.Instant;

public interface ClockProvider {

    Instant now();

    static ClockProvider system() {
        return Instant::now;
    }
}
