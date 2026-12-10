package io.k9ops.application.auth;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Removes expired or revoked sessions 30 days after they stop being valid. */
@Component
public class SessionHousekeeping {

    private static final Logger LOG = LoggerFactory.getLogger(SessionHousekeeping.class);

    private final SessionService sessionService;

    public SessionHousekeeping(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Scheduled(cron = "0 20 * * * *")
    public void purge() {
        int removed = sessionService.purgeExpiredOrRevoked(Duration.ofDays(30));
        if (removed > 0) {
            LOG.info("Removed {} expired or revoked sessions", removed);
        }
    }
}
