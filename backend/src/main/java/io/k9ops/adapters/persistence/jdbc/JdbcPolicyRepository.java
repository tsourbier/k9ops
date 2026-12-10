package io.k9ops.adapters.persistence.jdbc;

import io.k9ops.application.port.PolicyRepository;
import io.k9ops.domain.policy.SystemPolicy;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcPolicyRepository implements PolicyRepository {

    private static final String SELECT = """
            SELECT id, single_operator_mode, mfa_required_for_privileged_roles, audit_retention_days,
                   check_retention_days, finding_stale_after_seconds, finding_retention_days,
                   sbom_stale_after_seconds, ephemeral_resource_retention_days,
                   push_reporting_interval_seconds, execution_log_retention_days,
                   installation_completed_at, updated_by_user_id, updated_at, version
            FROM system_settings
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcPolicyRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<SystemPolicy> find() {
        List<SystemPolicy> rows = jdbc.query(SELECT + " WHERE id = 1", new MapSqlParameterSource(), MAPPER);
        return rows.stream().findFirst();
    }

    @Override
    public void insert(SystemPolicy policy) {
        String sql = """
                INSERT INTO system_settings (id, single_operator_mode, mfa_required_for_privileged_roles,
                    audit_retention_days, check_retention_days, finding_stale_after_seconds,
                    finding_retention_days, sbom_stale_after_seconds, ephemeral_resource_retention_days,
                    push_reporting_interval_seconds, execution_log_retention_days,
                    installation_completed_at, updated_by_user_id, updated_at, version)
                VALUES (:id, :singleOperatorMode, :mfaRequired, :auditRetentionDays, :checkRetentionDays,
                    :findingStaleAfterSeconds, :findingRetentionDays, :sbomStaleAfterSeconds,
                    :ephemeralResourceRetentionDays, :pushReportingIntervalSeconds, :executionLogRetentionDays,
                    :installationCompletedAt, :updatedByUserId, :updatedAt, :version)
                """;
        jdbc.update(sql, params(policy));
    }

    @Override
    public boolean update(SystemPolicy policy) {
        String sql = """
                UPDATE system_settings SET single_operator_mode = :singleOperatorMode,
                    mfa_required_for_privileged_roles = :mfaRequired, audit_retention_days = :auditRetentionDays,
                    check_retention_days = :checkRetentionDays, finding_stale_after_seconds = :findingStaleAfterSeconds,
                    finding_retention_days = :findingRetentionDays, sbom_stale_after_seconds = :sbomStaleAfterSeconds,
                    ephemeral_resource_retention_days = :ephemeralResourceRetentionDays,
                    push_reporting_interval_seconds = :pushReportingIntervalSeconds,
                    execution_log_retention_days = :executionLogRetentionDays,
                    updated_by_user_id = :updatedByUserId, updated_at = :updatedAt, version = version + 1
                WHERE id = :id AND version = :version
                """;
        return jdbc.update(sql, params(policy)) == 1;
    }

    private MapSqlParameterSource params(SystemPolicy policy) {
        return new MapSqlParameterSource()
                .addValue("id", policy.id())
                .addValue("singleOperatorMode", policy.singleOperatorMode())
                .addValue("mfaRequired", policy.mfaRequiredForPrivilegedRoles())
                .addValue("auditRetentionDays", policy.auditRetentionDays())
                .addValue("checkRetentionDays", policy.checkRetentionDays())
                .addValue("findingStaleAfterSeconds", policy.findingStaleAfterSeconds())
                .addValue("findingRetentionDays", policy.findingRetentionDays())
                .addValue("sbomStaleAfterSeconds", policy.sbomStaleAfterSeconds())
                .addValue("ephemeralResourceRetentionDays", policy.ephemeralResourceRetentionDays())
                .addValue("pushReportingIntervalSeconds", policy.pushReportingIntervalSeconds())
                .addValue("executionLogRetentionDays", policy.executionLogRetentionDays())
                .addValue("installationCompletedAt", policy.installationCompletedAt() == null ? null
                        : OffsetDateTime.ofInstant(policy.installationCompletedAt(), ZoneOffset.UTC))
                .addValue("updatedByUserId", policy.updatedByUserId())
                .addValue("updatedAt", OffsetDateTime.ofInstant(policy.updatedAt(), ZoneOffset.UTC))
                .addValue("version", policy.version());
    }

    private static final RowMapper<SystemPolicy> MAPPER = (rs, rowNum) -> new SystemPolicy(
            rs.getShort("id"),
            rs.getBoolean("single_operator_mode"),
            rs.getBoolean("mfa_required_for_privileged_roles"),
            rs.getInt("audit_retention_days"),
            rs.getInt("check_retention_days"),
            rs.getInt("finding_stale_after_seconds"),
            rs.getInt("finding_retention_days"),
            rs.getInt("sbom_stale_after_seconds"),
            rs.getInt("ephemeral_resource_retention_days"),
            (Integer) rs.getObject("push_reporting_interval_seconds"),
            (Integer) rs.getObject("execution_log_retention_days"),
            instant(rs, "installation_completed_at"),
            rs.getObject("updated_by_user_id", UUID.class),
            instant(rs, "updated_at"),
            rs.getInt("version"));

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
