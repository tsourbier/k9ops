package io.k9ops.adapters.persistence.jdbc;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.k9ops.application.port.AuditRepository;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditActorType;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.audit.AuditOutcome;
import io.k9ops.domain.audit.AuditSeverity;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAuditRepository implements AuditRepository {

    private static final String SELECT = """
            SELECT id, occurred_at, correlation_id, actor_type, actor_user_id, actor_service_id,
                   action, severity, target_type, target_id, herd_id, herd_environment_id,
                   maintenance_operation_id, outcome, single_operator_override, details_json
            FROM audit_events
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public JdbcAuditRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public void insert(AuditEvent event) {
        String sql = """
                INSERT INTO audit_events (id, occurred_at, correlation_id, actor_type, actor_user_id,
                    actor_service_id, action, severity, target_type, target_id, herd_id,
                    herd_environment_id, maintenance_operation_id, outcome, single_operator_override,
                    details_json)
                VALUES (:id, :occurredAt, :correlationId, :actorType, :actorUserId, :actorServiceId,
                    :action, :severity, :targetType, :targetId, :herdId, :herdEnvironmentId,
                    :maintenanceOperationId, :outcome, :singleOperatorOverride, CAST(:details AS jsonb))
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", event.id())
                .addValue("occurredAt", OffsetDateTime.ofInstant(event.occurredAt(), ZoneOffset.UTC))
                .addValue("correlationId", event.correlationId())
                .addValue("actorType", event.actorType().name())
                .addValue("actorUserId", event.actorUserId())
                .addValue("actorServiceId", event.actorServiceId())
                .addValue("action", event.action().name())
                .addValue("severity", event.severity().name())
                .addValue("targetType", event.targetType())
                .addValue("targetId", event.targetId())
                .addValue("herdId", event.herdId())
                .addValue("herdEnvironmentId", event.herdEnvironmentId())
                .addValue("maintenanceOperationId", event.maintenanceOperationId())
                .addValue("outcome", event.outcome().name())
                .addValue("singleOperatorOverride", event.singleOperatorOverride())
                .addValue("details", toJson(event.details()));
        jdbc.update(sql, params);
    }

    private String toJson(Map<String, Object> details) {
        try {
            return objectMapper.writeValueAsString(details == null ? Map.of() : details);
        } catch (Exception e) {
            return "{}";
        }
    }

    @Override
    public List<AuditEvent> query(AuditQuery query) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = where(query, params);
        params.addValue("limit", query.size());
        params.addValue("offset", query.offset());
        return jdbc.query(SELECT + where + " ORDER BY occurred_at DESC, id DESC LIMIT :limit OFFSET :offset",
                params, MAPPER);
    }

    @Override
    public long count(AuditQuery query) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = where(query, params);
        Long count = jdbc.queryForObject("SELECT count(*) FROM audit_events " + where, params, Long.class);
        return count == null ? 0L : count;
    }

    private String where(AuditQuery query, MapSqlParameterSource params) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (query.from() != null) {
            where.append(" AND occurred_at >= :from");
            params.addValue("from", OffsetDateTime.ofInstant(query.from(), ZoneOffset.UTC));
        }
        if (query.to() != null) {
            where.append(" AND occurred_at <= :to");
            params.addValue("to", OffsetDateTime.ofInstant(query.to(), ZoneOffset.UTC));
        }
        if (query.actorType() != null) {
            where.append(" AND actor_type = :actorType");
            params.addValue("actorType", query.actorType().name());
        }
        if (query.actorId() != null) {
            where.append(" AND (actor_user_id = :actorId OR actor_service_id = :actorId)");
            params.addValue("actorId", query.actorId());
        }
        if (query.action() != null) {
            where.append(" AND action = :action");
            params.addValue("action", query.action().name());
        }
        if (query.severity() != null) {
            where.append(" AND severity = :severity");
            params.addValue("severity", query.severity().name());
        }
        if (query.targetType() != null && !query.targetType().isBlank()) {
            where.append(" AND target_type = :targetType");
            params.addValue("targetType", query.targetType());
        }
        if (query.targetId() != null && !query.targetId().isBlank()) {
            where.append(" AND target_id = :targetId");
            params.addValue("targetId", query.targetId());
        }
        if (query.outcome() != null) {
            where.append(" AND outcome = :outcome");
            params.addValue("outcome", query.outcome().name());
        }
        return where.toString();
    }

    private final RowMapper<AuditEvent> MAPPER = (rs, rowNum) -> new AuditEvent(
            rs.getObject("id", UUID.class),
            instant(rs, "occurred_at"),
            rs.getString("correlation_id"),
            AuditActorType.valueOf(rs.getString("actor_type")),
            rs.getObject("actor_user_id", UUID.class),
            rs.getObject("actor_service_id", UUID.class),
            AuditAction.valueOf(rs.getString("action")),
            AuditSeverity.valueOf(rs.getString("severity")),
            rs.getString("target_type"),
            rs.getString("target_id"),
            rs.getObject("herd_id", UUID.class),
            rs.getObject("herd_environment_id", UUID.class),
            rs.getObject("maintenance_operation_id", UUID.class),
            AuditOutcome.valueOf(rs.getString("outcome")),
            rs.getBoolean("single_operator_override"),
            details(rs.getString("details_json")));

    private Map<String, Object> details(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() { });
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
