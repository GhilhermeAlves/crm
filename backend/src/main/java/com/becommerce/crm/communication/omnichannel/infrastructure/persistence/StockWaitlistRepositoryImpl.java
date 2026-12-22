package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.port.output.StockWaitlistRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.List;
import java.util.UUID;

@Repository
public class StockWaitlistRepositoryImpl implements StockWaitlistRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public StockWaitlistRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(UUID companyId, UUID itemId, UUID conversationId, UUID contactId, Integer quantity) {
        jdbc.update("""
                INSERT INTO stock_waitlist (company_id, catalog_item_id, conversation_id, contact_id, quantity)
                VALUES (:companyId, :itemId, :conversationId, :contactId, :quantity)
                ON CONFLICT (catalog_item_id, conversation_id) WHERE notified_at IS NULL
                DO UPDATE SET quantity = EXCLUDED.quantity, contact_id = COALESCE(EXCLUDED.contact_id,
                              stock_waitlist.contact_id)
                """, new MapSqlParameterSource("companyId", companyId)
                .addValue("itemId", itemId)
                .addValue("conversationId", conversationId)
                .addValue("contactId", contactId, Types.OTHER)
                .addValue("quantity", quantity, Types.INTEGER));
    }

    @Override
    public List<Entry> pending(UUID companyId, UUID itemId) {
        return jdbc.query("""
                SELECT id, conversation_id, quantity FROM stock_waitlist
                 WHERE company_id = :companyId AND catalog_item_id = :itemId AND notified_at IS NULL
                 ORDER BY created_at
                """, new MapSqlParameterSource("companyId", companyId).addValue("itemId", itemId),
                (rs, n) -> new Entry(rs.getObject("id", UUID.class), rs.getObject("conversation_id", UUID.class),
                        (Integer) rs.getObject("quantity")));
    }

    @Override
    public void markNotified(UUID companyId, UUID entryId) {
        jdbc.update("""
                UPDATE stock_waitlist SET notified_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :id
                """, new MapSqlParameterSource("companyId", companyId).addValue("id", entryId));
    }
}
