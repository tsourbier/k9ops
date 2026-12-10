package io.k9ops.application.port;

import io.k9ops.domain.identity.LoginAttempt;
import java.time.Instant;

public interface LoginAttemptRepository {

    void insert(LoginAttempt attempt);

    long countFailuresBySubject(String subjectHash, Instant since);

    long countFailuresBySource(String sourceHash, Instant since);

    int deleteBySubjectSince(String subjectHash, Instant since);

    int deleteSubject(String subjectHash);

    int deleteOlderThan(Instant cutoff);
}
