package com.becommerce.crm.sales.pipeline.infrastructure.persistence;

import com.becommerce.crm.sales.pipeline.application.dto.OpportunityDetails.Summary;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityDetails.TrailStage;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityItem;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityDetailsRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class OpportunityDetailsRepositoryImpl implements OpportunityDetailsRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public OpportunityDetailsRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Summary summary(UUID companyId, UUID opportunityId) {
        return jdbc.queryForObject("""
                SELECT o.number, p.name AS pipeline_name, COALESCE(o.stage_entered_at, o.created_at) AS entered_at,
                       NULLIF(TRIM(CONCAT_WS(' ', c.first_name, c.last_name)), '') AS contact_name,
                       COALESCE(NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), ''), u.email) AS assignee_name
                  FROM opportunities o
                  JOIN pipelines p ON p.id = o.pipeline_id
                  LEFT JOIN contacts c ON c.id = o.contact_id
                  LEFT JOIN users u ON u.id = o.assigned_to
                 WHERE o.company_id = :companyId AND o.id = :id
                """, params(companyId, opportunityId), (rs, n) -> new Summary(rs.getObject("number", Long.class),
                rs.getString("pipeline_name"), rs.getString("contact_name"), rs.getString("assignee_name"),
                time(rs, "entered_at")));
    }

    @Override
    public List<TrailStage> stages(UUID companyId, UUID opportunityId) {
        return jdbc.query("""
                SELECT s.id, s.name, s.color, s.probability,
                       (SELECT MAX(e.created_at) FROM opportunity_events e
                         WHERE e.company_id = :companyId AND e.opportunity_id = :id AND e.to_stage_id = s.id
                           AND e.type IN ('CREATED', 'STAGE')) AS entered_at
                  FROM stages s
                  JOIN opportunities o ON o.pipeline_id = s.pipeline_id
                 WHERE o.company_id = :companyId AND o.id = :id
                 ORDER BY s."order", s.created_at
                """, params(companyId, opportunityId), (rs, n) -> new TrailStage(rs.getObject("id", UUID.class),
                rs.getString("name"), rs.getString("color"), rs.getInt("probability"), time(rs, "entered_at")));
    }

    @Override
    public Optional<UUID> lastConversation(UUID companyId, UUID contactId) {
        return jdbc.queryForList("""
                SELECT id FROM omnichannel_conversations
                 WHERE company_id = :companyId AND contact_id = :id AND NOT is_group
                 ORDER BY last_message_at DESC NULLS LAST LIMIT 1
                """, params(companyId, contactId), UUID.class).stream().findFirst();
    }

    @Override
    public List<OpportunityItem> items(UUID companyId, UUID opportunityId) {
        return jdbc.query("""
                SELECT id, catalog_item_id, name, quantity, unit_price FROM opportunity_items
                 WHERE company_id = :companyId AND opportunity_id = :id ORDER BY created_at, id
                """, params(companyId, opportunityId), (rs, n) -> new OpportunityItem(rs.getObject("id", UUID.class),
                rs.getObject("catalog_item_id", UUID.class), rs.getString("name"), rs.getBigDecimal("quantity"),
                rs.getBigDecimal("unit_price")));
    }

    @Override
    public Optional<CatalogPrice> catalogItem(UUID companyId, UUID catalogItemId) {
        return jdbc.query("SELECT name, price FROM catalog_items WHERE company_id = :companyId AND id = :id AND active",
                params(companyId, catalogItemId), (rs, n) -> new CatalogPrice(rs.getString("name"),
                        rs.getBigDecimal("price"))).stream().findFirst();
    }

    @Override
    public void addItem(UUID companyId, UUID opportunityId, OpportunityItem item) {
        jdbc.update("""
                INSERT INTO opportunity_items (id, company_id, opportunity_id, catalog_item_id, name, quantity,
                                               unit_price, created_at)
                VALUES (:itemId, :companyId, :id, :catalogItemId, :name, :quantity, :unitPrice, clock_timestamp())
                """, params(companyId, opportunityId).addValue("itemId", item.id())
                .addValue("catalogItemId", item.catalogItemId()).addValue("name", item.name())
                .addValue("quantity", item.quantity()).addValue("unitPrice", item.unitPrice()));
    }

    @Override
    public void updateItem(UUID companyId, UUID itemId, BigDecimal quantity, BigDecimal unitPrice) {
        jdbc.update("""
                UPDATE opportunity_items SET quantity = :quantity, unit_price = :unitPrice,
                       updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :id
                """, params(companyId, itemId).addValue("quantity", quantity).addValue("unitPrice", unitPrice));
    }

    @Override
    public void removeItem(UUID companyId, UUID itemId) {
        jdbc.update("DELETE FROM opportunity_items WHERE company_id = :companyId AND id = :id",
                params(companyId, itemId));
    }

    private static MapSqlParameterSource params(UUID companyId, UUID id) {
        return new MapSqlParameterSource("companyId", companyId).addValue("id", id);
    }

    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }
}
