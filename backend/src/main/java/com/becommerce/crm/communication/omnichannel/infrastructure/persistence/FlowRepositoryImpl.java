package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.FlowResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowStep;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class FlowRepositoryImpl implements FlowRepository {

    private static final TypeReference<List<FlowStep>> STEPS = new TypeReference<>() { };
    /** Enquanto um passo roda, a execução fica reservada por este tempo (se o servidor cair, volta depois). */
    private static final long LEASE_MINUTES = 10;

    private static final String RUN_COLUMNS = """
            id, conversation_id, flow_name, steps::text AS steps, stop_on_reply, step_index, next_run_at, status,
            started_by, started_by_name, created_at
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;

    public FlowRepositoryImpl(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public List<FlowResponse> list(UUID companyId) {
        return jdbc.query("""
                SELECT id, name, stop_on_reply, steps::text AS steps FROM omnichannel_flows
                 WHERE company_id = :companyId ORDER BY lower(name)
                """, new MapSqlParameterSource("companyId", companyId), this::flow);
    }

    @Override
    public Optional<FlowResponse> find(UUID companyId, UUID id) {
        return jdbc.query("""
                SELECT id, name, stop_on_reply, steps::text AS steps FROM omnichannel_flows
                 WHERE company_id = :companyId AND id = :id
                """, new MapSqlParameterSource("companyId", companyId).addValue("id", id), this::flow)
                .stream().findFirst();
    }

    @Override
    public void insert(UUID companyId, FlowResponse flow) {
        jdbc.update("""
                INSERT INTO omnichannel_flows (id, company_id, name, stop_on_reply, steps)
                VALUES (:id, :companyId, :name, :stopOnReply, CAST(:steps AS jsonb))
                """, flowParams(companyId, flow));
    }

    @Override
    public boolean update(UUID companyId, FlowResponse flow) {
        return jdbc.update("""
                UPDATE omnichannel_flows
                   SET name = :name, stop_on_reply = :stopOnReply, steps = CAST(:steps AS jsonb),
                       updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :id
                """, flowParams(companyId, flow)) > 0;
    }

    @Override
    public boolean delete(UUID companyId, UUID id) {
        return jdbc.update("DELETE FROM omnichannel_flows WHERE company_id = :companyId AND id = :id",
                new MapSqlParameterSource("companyId", companyId).addValue("id", id)) > 0;
    }

    @Override
    public boolean insertRun(UUID companyId, UUID flowId, Run run) {
        try {
            jdbc.update("""
                    INSERT INTO omnichannel_flow_runs (id, company_id, flow_id, conversation_id, flow_name, steps,
                                                       stop_on_reply, step_index, next_run_at, status, started_by,
                                                       started_by_name, created_at)
                    VALUES (:id, :companyId, :flowId, :conversationId, :flowName, CAST(:steps AS jsonb),
                            :stopOnReply, :stepIndex, :nextRunAt, 'RUNNING', :startedBy, :startedByName, :createdAt)
                    """, new MapSqlParameterSource()
                    .addValue("id", run.id())
                    .addValue("companyId", companyId)
                    .addValue("flowId", flowId)
                    .addValue("conversationId", run.conversationId())
                    .addValue("flowName", run.flowName())
                    .addValue("steps", write(run.steps()))
                    .addValue("stopOnReply", run.stopOnReply())
                    .addValue("stepIndex", run.stepIndex())
                    .addValue("nextRunAt", run.nextRunAt())
                    .addValue("startedBy", run.startedBy())
                    .addValue("startedByName", run.startedByName())
                    .addValue("createdAt", run.createdAt()));
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public Optional<Run> findRun(UUID companyId, UUID id) {
        return jdbc.query("SELECT " + RUN_COLUMNS + " FROM omnichannel_flow_runs WHERE company_id = :companyId AND id = :id",
                new MapSqlParameterSource("companyId", companyId).addValue("id", id), this::run).stream().findFirst();
    }

    @Override
    public Optional<Run> findRunning(UUID companyId, UUID conversationId) {
        return jdbc.query("SELECT " + RUN_COLUMNS + """
                 FROM omnichannel_flow_runs
                 WHERE company_id = :companyId AND conversation_id = :conversationId AND status = 'RUNNING'
                """, new MapSqlParameterSource("companyId", companyId).addValue("conversationId", conversationId),
                this::run).stream().findFirst();
    }

    @Override
    public boolean claim(UUID companyId, UUID id, int stepIndex, LocalDateTime now) {
        return jdbc.update("""
                UPDATE omnichannel_flow_runs SET next_run_at = :lease
                 WHERE company_id = :companyId AND id = :id AND status = 'RUNNING'
                   AND step_index = :stepIndex AND next_run_at <= :now
                """, new MapSqlParameterSource("companyId", companyId).addValue("id", id)
                .addValue("stepIndex", stepIndex).addValue("now", now)
                .addValue("lease", now.plusMinutes(LEASE_MINUTES))) > 0;
    }

    @Override
    public void advance(UUID companyId, UUID id, int stepIndex, LocalDateTime nextRunAt) {
        jdbc.update("""
                UPDATE omnichannel_flow_runs SET step_index = :stepIndex, next_run_at = :nextRunAt
                 WHERE company_id = :companyId AND id = :id AND status = 'RUNNING'
                """, new MapSqlParameterSource("companyId", companyId).addValue("id", id)
                .addValue("stepIndex", stepIndex).addValue("nextRunAt", nextRunAt));
    }

    @Override
    public boolean finish(UUID companyId, UUID id, RunStatus status, String error, LocalDateTime now) {
        return jdbc.update("""
                UPDATE omnichannel_flow_runs
                   SET status = :status, last_error = :error, next_run_at = NULL, finished_at = :now
                 WHERE company_id = :companyId AND id = :id AND status = 'RUNNING'
                """, new MapSqlParameterSource("companyId", companyId).addValue("id", id)
                .addValue("status", status.name()).addValue("now", now)
                .addValue("error", error == null ? null : error.length() > 255 ? error.substring(0, 255) : error)) > 0;
    }

    private MapSqlParameterSource flowParams(UUID companyId, FlowResponse flow) {
        return new MapSqlParameterSource()
                .addValue("id", flow.id())
                .addValue("companyId", companyId)
                .addValue("name", flow.name())
                .addValue("stopOnReply", flow.stopOnReply())
                .addValue("steps", write(flow.steps()));
    }

    private FlowResponse flow(ResultSet rs, int n) throws SQLException {
        return new FlowResponse(rs.getObject("id", UUID.class), rs.getString("name"),
                rs.getBoolean("stop_on_reply"), read(rs.getString("steps")));
    }

    private Run run(ResultSet rs, int n) throws SQLException {
        Timestamp next = rs.getTimestamp("next_run_at");
        return new Run(rs.getObject("id", UUID.class), rs.getObject("conversation_id", UUID.class),
                rs.getString("flow_name"), read(rs.getString("steps")), rs.getBoolean("stop_on_reply"),
                rs.getInt("step_index"), next == null ? null : next.toLocalDateTime(),
                RunStatus.valueOf(rs.getString("status")), rs.getObject("started_by", UUID.class),
                rs.getString("started_by_name"), rs.getTimestamp("created_at").toLocalDateTime());
    }

    private String write(List<FlowStep> steps) {
        try {
            return json.writeValueAsString(steps);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Passos do fluxo inválidos", e);
        }
    }

    private List<FlowStep> read(String text) {
        try {
            return json.readValue(text, STEPS);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Passos do fluxo ilegíveis", e);
        }
    }

    @Override
    public java.util.Map<String, Object> variables(UUID companyId, UUID runId) {
        String raw = jdbc.query("SELECT variables::text FROM omnichannel_flow_runs WHERE company_id = :companyId AND id = :id",
                new MapSqlParameterSource("companyId", companyId).addValue("id", runId),
                (rs, i) -> rs.getString(1)).stream().findFirst().orElse(null);
        if (raw == null || raw.isBlank()) {
            return java.util.Map.of();
        }
        try {
            return json.readValue(raw, new TypeReference<java.util.Map<String, Object>>() { });
        } catch (Exception e) {
            return java.util.Map.of();
        }
    }

    @Override
    public void mergeVariables(UUID companyId, UUID runId, java.util.Map<String, Object> variables) {
        if (variables == null || variables.isEmpty()) {
            return;
        }
        String value;
        try {
            value = json.writeValueAsString(variables);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        jdbc.update("""
                UPDATE omnichannel_flow_runs SET variables = variables || CAST(:vars AS jsonb)
                 WHERE company_id = :companyId AND id = :id
                """, new MapSqlParameterSource("companyId", companyId).addValue("id", runId).addValue("vars", value));
    }

    @Override
    public Optional<Run> lastRunInCurrentTicket(UUID companyId, UUID conversationId) {
        return jdbc.query("SELECT " + RUN_COLUMNS + """
                 FROM omnichannel_flow_runs r
                 WHERE r.company_id = :companyId AND r.conversation_id = :conversationId
                   AND r.created_at >= COALESCE((SELECT max(t.opened_at) FROM omnichannel_tickets t
                                                  WHERE t.company_id = :companyId
                                                    AND t.conversation_id = :conversationId
                                                    AND t.closed_at IS NULL), '-infinity'::timestamp)
                 ORDER BY r.created_at DESC
                 LIMIT 1
                """, new MapSqlParameterSource("companyId", companyId).addValue("conversationId", conversationId),
                this::run).stream().findFirst();
    }
}
