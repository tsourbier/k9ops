package io.k9ops.adapters.persistence.jdbc;

import io.k9ops.application.port.HerdRepository;
import io.k9ops.domain.herd.Herd;
import io.k9ops.domain.herd.HerdEnvironment;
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
public class JdbcHerdRepository implements HerdRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcHerdRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insertHerd(Herd herd) {
        String sql = """
                INSERT INTO herds (id, slug, name, description, is_system_managed,
                    push_reporting_interval_seconds, health_status, health_reason, created_at, updated_at, version)
                VALUES (:id, :slug, :name, :description, :systemManaged, :pushInterval,
                    :healthStatus, :healthReason, :createdAt, :updatedAt, :version)
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("id", herd.id())
                .addValue("slug", herd.slug())
                .addValue("name", herd.name())
                .addValue("description", herd.description())
                .addValue("systemManaged", herd.systemManaged())
                .addValue("pushInterval", herd.pushReportingIntervalSeconds())
                .addValue("healthStatus", herd.healthStatus())
                .addValue("healthReason", herd.healthReason())
                .addValue("createdAt", OffsetDateTime.ofInstant(herd.createdAt(), ZoneOffset.UTC))
                .addValue("updatedAt", OffsetDateTime.ofInstant(herd.updatedAt(), ZoneOffset.UTC))
                .addValue("version", herd.version()));
    }

    @Override
    public void insertEnvironment(HerdEnvironment environment) {
        String sql = """
                INSERT INTO herd_environments (id, herd_id, slug, name, kind, ephemeral, reachability_mode,
                    lifecycle_state, require_staging_validation, push_reporting_interval_seconds,
                    health_status, health_reason, created_at, updated_at, version)
                VALUES (:id, :herdId, :slug, :name, :kind, :ephemeral, :reachabilityMode, :lifecycleState,
                    :requireStagingValidation, :pushInterval, :healthStatus, :healthReason,
                    :createdAt, :updatedAt, :version)
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("id", environment.id())
                .addValue("herdId", environment.herdId())
                .addValue("slug", environment.slug())
                .addValue("name", environment.name())
                .addValue("kind", environment.kind())
                .addValue("ephemeral", environment.ephemeral())
                .addValue("reachabilityMode", environment.reachabilityMode())
                .addValue("lifecycleState", environment.lifecycleState())
                .addValue("requireStagingValidation", environment.requireStagingValidation())
                .addValue("pushInterval", environment.pushReportingIntervalSeconds())
                .addValue("healthStatus", environment.healthStatus())
                .addValue("healthReason", environment.healthReason())
                .addValue("createdAt", OffsetDateTime.ofInstant(environment.createdAt(), ZoneOffset.UTC))
                .addValue("updatedAt", OffsetDateTime.ofInstant(environment.updatedAt(), ZoneOffset.UTC))
                .addValue("version", environment.version()));
    }

    @Override
    public Optional<Herd> findHerdBySlug(String slug) {
        List<Herd> rows = jdbc.query("""
                SELECT id, slug, name, description, is_system_managed, push_reporting_interval_seconds,
                       health_status, health_reason, created_at, updated_at, version
                FROM herds WHERE slug = :slug
                """, Map.of("slug", slug), HERD_MAPPER);
        return rows.stream().findFirst();
    }

    @Override
    public Optional<HerdEnvironment> findEnvironment(UUID herdId, String slug) {
        List<HerdEnvironment> rows = jdbc.query("""
                SELECT id, herd_id, slug, name, kind, ephemeral, reachability_mode, lifecycle_state,
                       require_staging_validation, push_reporting_interval_seconds, health_status,
                       health_reason, created_at, updated_at, version
                FROM herd_environments WHERE herd_id = :herdId AND slug = :slug
                """, Map.of("herdId", herdId, "slug", slug), ENVIRONMENT_MAPPER);
        return rows.stream().findFirst();
    }

    private static final RowMapper<Herd> HERD_MAPPER = (rs, rowNum) -> new Herd(
            rs.getObject("id", UUID.class),
            rs.getString("slug"),
            rs.getString("name"),
            rs.getString("description"),
            rs.getBoolean("is_system_managed"),
            (Integer) rs.getObject("push_reporting_interval_seconds"),
            rs.getString("health_status"),
            rs.getString("health_reason"),
            instant(rs, "created_at"),
            instant(rs, "updated_at"),
            rs.getInt("version"));

    private static final RowMapper<HerdEnvironment> ENVIRONMENT_MAPPER = (rs, rowNum) -> new HerdEnvironment(
            rs.getObject("id", UUID.class),
            rs.getObject("herd_id", UUID.class),
            rs.getString("slug"),
            rs.getString("name"),
            rs.getString("kind"),
            rs.getBoolean("ephemeral"),
            rs.getString("reachability_mode"),
            rs.getString("lifecycle_state"),
            rs.getBoolean("require_staging_validation"),
            (Integer) rs.getObject("push_reporting_interval_seconds"),
            rs.getString("health_status"),
            rs.getString("health_reason"),
            instant(rs, "created_at"),
            instant(rs, "updated_at"),
            rs.getInt("version"));

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
