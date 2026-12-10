package io.k9ops.adapters.persistence.jdbc;

import io.k9ops.application.port.SessionRepository;
import io.k9ops.domain.identity.RevokeReason;
import io.k9ops.domain.identity.SessionState;
import io.k9ops.domain.identity.UserSession;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcSessionRepository implements SessionRepository {

    private static final String SELECT = """
            SELECT id, user_id, token_hash, state, created_at, last_seen_at, idle_expires_at,
                   absolute_expires_at, revoked_at, revoke_reason, created_ip, user_agent, version
            FROM user_sessions
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcSessionRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insert(UserSession session) {
        String sql = """
                INSERT INTO user_sessions (id, user_id, token_hash, state, created_at, last_seen_at,
                    idle_expires_at, absolute_expires_at, revoked_at, revoke_reason, created_ip,
                    user_agent, version)
                VALUES (:id, :userId, :tokenHash, :state, :createdAt, :lastSeenAt, :idleExpiresAt,
                    :absoluteExpiresAt, :revokedAt, :revokeReason, CAST(:createdIp AS inet), :userAgent, :version)
                """;
        jdbc.update(sql, params(session));
    }

    @Override
    public Optional<UserSession> findByTokenHash(String tokenHash) {
        List<UserSession> rows = jdbc.query(SELECT + " WHERE token_hash = :tokenHash",
                Map.of("tokenHash", tokenHash), MAPPER);
        return rows.stream().findFirst();
    }

    @Override
    public Optional<UserSession> findById(UUID id) {
        List<UserSession> rows = jdbc.query(SELECT + " WHERE id = :id", Map.of("id", id), MAPPER);
        return rows.stream().findFirst();
    }

    @Override
    public boolean update(UserSession session) {
        String sql = """
                UPDATE user_sessions SET token_hash = :tokenHash, state = :state, last_seen_at = :lastSeenAt,
                    idle_expires_at = :idleExpiresAt, absolute_expires_at = :absoluteExpiresAt,
                    revoked_at = :revokedAt, revoke_reason = :revokeReason, version = version + 1
                WHERE id = :id AND version = :version
                """;
        return jdbc.update(sql, params(session)) == 1;
    }

    @Override
    public int revokeAllForUser(UUID userId, UUID exceptSessionId, Instant revokedAt, RevokeReason reason) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userId", userId)
                .addValue("revokedAt", OffsetDateTime.ofInstant(revokedAt, ZoneOffset.UTC))
                .addValue("reason", reason.name());
        String sql = """
                UPDATE user_sessions SET revoked_at = :revokedAt, revoke_reason = :reason, version = version + 1
                WHERE user_id = :userId AND revoked_at IS NULL
                """;
        if (exceptSessionId != null) {
            sql += " AND id <> :exceptId";
            params.addValue("exceptId", exceptSessionId);
        }
        return jdbc.update(sql, params);
    }

    @Override
    public int deleteExpiredOrRevokedBefore(Instant cutoff) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("cutoff", OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC));
        String sql = """
                DELETE FROM user_sessions
                WHERE (revoked_at IS NOT NULL AND revoked_at < :cutoff)
                   OR (revoked_at IS NULL AND (idle_expires_at < :cutoff OR absolute_expires_at < :cutoff))
                """;
        return jdbc.update(sql, params);
    }

    @Override
    public void deleteById(UUID id) {
        jdbc.update("DELETE FROM user_sessions WHERE id = :id", Map.of("id", id));
    }

    private MapSqlParameterSource params(UserSession session) {
        return new MapSqlParameterSource()
                .addValue("id", session.id())
                .addValue("userId", session.userId())
                .addValue("tokenHash", session.tokenHash())
                .addValue("state", session.state().name())
                .addValue("createdAt", OffsetDateTime.ofInstant(session.createdAt(), ZoneOffset.UTC))
                .addValue("lastSeenAt", OffsetDateTime.ofInstant(session.lastSeenAt(), ZoneOffset.UTC))
                .addValue("idleExpiresAt", OffsetDateTime.ofInstant(session.idleExpiresAt(), ZoneOffset.UTC))
                .addValue("absoluteExpiresAt", OffsetDateTime.ofInstant(session.absoluteExpiresAt(), ZoneOffset.UTC))
                .addValue("revokedAt", session.revokedAt() == null ? null : OffsetDateTime.ofInstant(session.revokedAt(), ZoneOffset.UTC))
                .addValue("revokeReason", session.revokeReason() == null ? null : session.revokeReason().name())
                .addValue("createdIp", session.createdIp())
                .addValue("userAgent", session.userAgent())
                .addValue("version", session.version());
    }

    private static final RowMapper<UserSession> MAPPER = (rs, rowNum) -> new UserSession(
            rs.getObject("id", UUID.class),
            rs.getObject("user_id", UUID.class),
            rs.getString("token_hash"),
            SessionState.valueOf(rs.getString("state")),
            instant(rs, "created_at"),
            instant(rs, "last_seen_at"),
            instant(rs, "idle_expires_at"),
            instant(rs, "absolute_expires_at"),
            instant(rs, "revoked_at"),
            rs.getString("revoke_reason") == null ? null : RevokeReason.valueOf(rs.getString("revoke_reason")),
            rs.getString("created_ip"),
            rs.getString("user_agent"),
            rs.getInt("version"));

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
