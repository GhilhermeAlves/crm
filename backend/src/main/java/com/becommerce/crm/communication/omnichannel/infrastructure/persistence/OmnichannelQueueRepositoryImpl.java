package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.QueueResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelQueueRepository;
import com.becommerce.crm.communication.omnichannel.domain.InboxQueue;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class OmnichannelQueueRepositoryImpl implements OmnichannelQueueRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public OmnichannelQueueRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<QueueResponse> listWithOpenCounts(UUID companyId) {
        return jdbc.query("""
                SELECT q.id, q.name,
                       (SELECT COUNT(*) FROM omnichannel_conversations c
                         WHERE c.queue_id = q.id AND c.status = 'OPEN') AS open_conversations
                  FROM omnichannel_queues q
                 WHERE q.company_id = :companyId
                 ORDER BY LOWER(q.name)
                """, new MapSqlParameterSource("companyId", companyId),
                (rs, n) -> new QueueResponse(rs.getObject("id", UUID.class), rs.getString("name"),
                        rs.getLong("open_conversations")));
    }

    @Override
    public Optional<InboxQueue> findById(UUID companyId, UUID id) {
        return jdbc.query("""
                SELECT id, company_id, name, created_at FROM omnichannel_queues
                 WHERE company_id = :companyId AND id = :id
                """, new MapSqlParameterSource("companyId", companyId).addValue("id", id),
                (rs, n) -> new InboxQueue(rs.getObject("id", UUID.class), rs.getObject("company_id", UUID.class),
                        rs.getString("name"), rs.getTimestamp("created_at").toLocalDateTime()))
                .stream().findFirst();
    }

    @Override
    public boolean existsByName(UUID companyId, String name, UUID exceptId) {
        Boolean exists = jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM omnichannel_queues
                                WHERE company_id = :companyId AND LOWER(name) = LOWER(:name)
                                  AND (CAST(:exceptId AS UUID) IS NULL OR id <> :exceptId))
                """, new MapSqlParameterSource("companyId", companyId).addValue("name", name)
                .addValue("exceptId", exceptId, java.sql.Types.OTHER), Boolean.class);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public InboxQueue insert(UUID companyId, String name) {
        UUID id = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("""
                INSERT INTO omnichannel_queues (id, company_id, name, created_at, updated_at)
                VALUES (:id, :companyId, :name, :now, :now)
                """, new MapSqlParameterSource("id", id).addValue("companyId", companyId)
                .addValue("name", name).addValue("now", java.sql.Timestamp.valueOf(now)));
        return new InboxQueue(id, companyId, name, now);
    }

    @Override
    public void rename(UUID companyId, UUID id, String name) {
        jdbc.update("""
                UPDATE omnichannel_queues SET name = :name, updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :id
                """, new MapSqlParameterSource("companyId", companyId).addValue("id", id).addValue("name", name));
    }

    @Override
    public void delete(UUID companyId, UUID id) {
        // FK ON DELETE SET NULL: as conversas da fila voltam para Geral.
        jdbc.update("DELETE FROM omnichannel_queues WHERE company_id = :companyId AND id = :id",
                new MapSqlParameterSource("companyId", companyId).addValue("id", id));
    }
}
