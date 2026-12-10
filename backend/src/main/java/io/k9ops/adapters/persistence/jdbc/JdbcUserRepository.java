package io.k9ops.adapters.persistence.jdbc;

import io.k9ops.application.port.UserRepository;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcUserRepository implements UserRepository {

    private static final String SELECT = """
            SELECT id, email, display_name, password_hash, role, mfa_enabled, mfa_secret_ref,
                   mfa_enrolled_at, mfa_enrollment_started_at, must_change_password,
                   password_changed_at, active, created_at, updated_at, version
            FROM users
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcUserRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<User> findById(UUID id) {
        List<User> rows = jdbc.query(SELECT + " WHERE id = :id", Map.of("id", id), MAPPER);
        return rows.stream().findFirst();
    }

    @Override
    public Optional<User> findByEmail(String normalizedEmail) {
        List<User> rows = jdbc.query(SELECT + " WHERE email = :email",
                Map.of("email", normalizedEmail.toLowerCase(Locale.ROOT)), MAPPER);
        return rows.stream().findFirst();
    }

    @Override
    public List<User> findPage(UserQuery query) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = buildWhere(query, params);
        String order = switch (query.sort() == null ? "email" : query.sort()) {
            case "displayName" -> "display_name";
            case "role" -> "role";
            case "createdAt" -> "created_at";
            default -> "email";
        };
        params.addValue("limit", query.size());
        params.addValue("offset", query.offset());
        String sql = SELECT + where + " ORDER BY " + order + " ASC, id ASC LIMIT :limit OFFSET :offset";
        return jdbc.query(sql, params, MAPPER);
    }

    @Override
    public long count(UserQuery query) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = buildWhere(query, params);
        Long count = jdbc.queryForObject("SELECT count(*) FROM users " + where, params, Long.class);
        return count == null ? 0L : count;
    }

    private String buildWhere(UserQuery query, MapSqlParameterSource params) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (query.search() != null && !query.search().isBlank()) {
            where.append(" AND (email ILIKE :search OR display_name ILIKE :search)");
            params.addValue("search", "%" + query.search().trim() + "%");
        }
        if (query.role() != null) {
            where.append(" AND role = :role");
            params.addValue("role", query.role().name());
        }
        if (query.active() != null) {
            where.append(" AND active = :active");
            params.addValue("active", query.active());
        }
        return where.toString();
    }

    @Override
    public void insert(User user) {
        String sql = """
                INSERT INTO users (id, email, display_name, password_hash, role, mfa_enabled,
                    mfa_secret_ref, mfa_enrolled_at, mfa_enrollment_started_at, must_change_password,
                    password_changed_at, active, created_at, updated_at, version)
                VALUES (:id, :email, :displayName, :passwordHash, :role, :mfaEnabled,
                    :mfaSecretRef, :mfaEnrolledAt, :mfaEnrollmentStartedAt, :mustChangePassword,
                    :passwordChangedAt, :active, :createdAt, :updatedAt, :version)
                """;
        jdbc.update(sql, params(user));
    }

    @Override
    public boolean update(User user) {
        String sql = """
                UPDATE users SET email = :email, display_name = :displayName, password_hash = :passwordHash,
                    role = :role, mfa_enabled = :mfaEnabled, mfa_secret_ref = :mfaSecretRef,
                    mfa_enrolled_at = :mfaEnrolledAt, mfa_enrollment_started_at = :mfaEnrollmentStartedAt,
                    must_change_password = :mustChangePassword, password_changed_at = :passwordChangedAt,
                    active = :active, updated_at = :updatedAt, version = version + 1
                WHERE id = :id AND version = :version
                """;
        return jdbc.update(sql, params(user)) == 1;
    }

    @Override
    public List<User> lockActiveAdmins() {
        return jdbc.query(SELECT + " WHERE role = 'ADMIN' AND active = TRUE ORDER BY id FOR UPDATE", MAPPER);
    }

    @Override
    public long countActiveAdmins() {
        Long count = jdbc.getJdbcTemplate().queryForObject(
                "SELECT count(*) FROM users WHERE role = 'ADMIN' AND active = TRUE", Long.class);
        return count == null ? 0L : count;
    }

    @Override
    public long countActiveUsers() {
        Long count = jdbc.getJdbcTemplate().queryForObject(
                "SELECT count(*) FROM users WHERE active = TRUE", Long.class);
        return count == null ? 0L : count;
    }

    @Override
    public List<User> findPendingMfaBefore(Instant cutoff) {
        return jdbc.query(SELECT + " WHERE mfa_enabled = FALSE AND mfa_secret_ref IS NOT NULL "
                + "AND mfa_enrollment_started_at IS NOT NULL AND mfa_enrollment_started_at < :cutoff",
                Map.of("cutoff", OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC)), MAPPER);
    }

    private MapSqlParameterSource params(User user) {
        return new MapSqlParameterSource()
                .addValue("id", user.id())
                .addValue("email", user.email())
                .addValue("displayName", user.displayName())
                .addValue("passwordHash", user.passwordHash())
                .addValue("role", user.role().name())
                .addValue("mfaEnabled", user.mfaEnabled())
                .addValue("mfaSecretRef", user.mfaSecretRef())
                .addValue("mfaEnrolledAt", user.mfaEnrolledAt() == null ? null : OffsetDateTime.ofInstant(user.mfaEnrolledAt(), ZoneOffset.UTC))
                .addValue("mfaEnrollmentStartedAt", user.mfaEnrollmentStartedAt() == null ? null : OffsetDateTime.ofInstant(user.mfaEnrollmentStartedAt(), ZoneOffset.UTC))
                .addValue("mustChangePassword", user.mustChangePassword())
                .addValue("passwordChangedAt", OffsetDateTime.ofInstant(user.passwordChangedAt(), ZoneOffset.UTC))
                .addValue("active", user.active())
                .addValue("createdAt", OffsetDateTime.ofInstant(user.createdAt(), ZoneOffset.UTC))
                .addValue("updatedAt", OffsetDateTime.ofInstant(user.updatedAt(), ZoneOffset.UTC))
                .addValue("version", user.version());
    }

    private static final RowMapper<User> MAPPER = (rs, rowNum) -> new User(
            rs.getObject("id", UUID.class),
            rs.getString("email"),
            rs.getString("display_name"),
            rs.getString("password_hash"),
            UserRole.valueOf(rs.getString("role")),
            rs.getBoolean("mfa_enabled"),
            rs.getString("mfa_secret_ref"),
            instant(rs, "mfa_enrolled_at"),
            instant(rs, "mfa_enrollment_started_at"),
            rs.getBoolean("must_change_password"),
            instant(rs, "password_changed_at"),
            rs.getBoolean("active"),
            instant(rs, "created_at"),
            instant(rs, "updated_at"),
            rs.getInt("version"));

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
