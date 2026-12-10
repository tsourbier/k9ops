package io.k9ops.adapters.persistence.jdbc;

import io.k9ops.application.port.LoginAttemptRepository;
import io.k9ops.domain.identity.LoginAttempt;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcLoginAttemptRepository implements LoginAttemptRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcLoginAttemptRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insert(LoginAttempt attempt) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", attempt.id())
                .addValue("subjectHash", attempt.subjectHash())
                .addValue("sourceHash", attempt.sourceHash())
                .addValue("occurredAt", OffsetDateTime.ofInstant(attempt.occurredAt(), ZoneOffset.UTC))
                .addValue("successful", attempt.successful());
        jdbc.update("""
                INSERT INTO login_attempts (id, subject_hash, source_hash, occurred_at, successful)
                VALUES (:id, :subjectHash, :sourceHash, :occurredAt, :successful)
                """, params);
    }

    @Override
    public long countFailuresBySubject(String subjectHash, Instant since) {
        return count("subject_hash", subjectHash, since);
    }

    @Override
    public long countFailuresBySource(String sourceHash, Instant since) {
        return count("source_hash", sourceHash, since);
    }

    private long count(String column, String hash, Instant since) {
        Long value = jdbc.queryForObject(
                "SELECT count(*) FROM login_attempts WHERE " + column + " = :hash AND successful = FALSE AND occurred_at >= :since",
                Map.of("hash", hash, "since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC)),
                Long.class);
        return value == null ? 0L : value;
    }

    @Override
    public int deleteBySubjectSince(String subjectHash, Instant since) {
        return jdbc.update("DELETE FROM login_attempts WHERE subject_hash = :hash AND occurred_at >= :since",
                Map.of("hash", subjectHash, "since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC)));
    }

    @Override
    public int deleteSubject(String subjectHash) {
        return jdbc.update("DELETE FROM login_attempts WHERE subject_hash = :hash", Map.of("hash", subjectHash));
    }

    @Override
    public int deleteOlderThan(Instant cutoff) {
        return jdbc.update("DELETE FROM login_attempts WHERE occurred_at < :cutoff",
                Map.of("cutoff", OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC)));
    }
}
