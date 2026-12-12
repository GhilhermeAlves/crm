package com.becommerce.crm.sales.order.infrastructure;

import com.becommerce.crm.sales.order.application.OrderRequest;
import com.becommerce.crm.sales.order.application.OrderView;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class OrderRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public OrderRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Pedidos mais recentes primeiro, com os itens. */
    public List<OrderView> findAll(UUID companyId, int limit) {
        return load(companyId, null, limit);
    }

    public Optional<OrderView> find(UUID companyId, UUID orderId) {
        return load(companyId, orderId, 1).stream().findFirst();
    }

    private List<OrderView> load(UUID companyId, UUID orderId, int limit) {
        MapSqlParameterSource p = new MapSqlParameterSource("companyId", companyId).addValue("id", orderId)
                .addValue("limit", limit);
        String filter = orderId == null ? "" : " AND id = :id";
        List<OrderView> orders = jdbc.query("SELECT * FROM sales_orders WHERE company_id = :companyId" + filter
                + " ORDER BY created_at DESC LIMIT :limit", p, (rs, n) -> order(rs, new ArrayList<>()));
        if (orders.isEmpty()) {
            return orders;
        }
        Map<UUID, List<OrderView.Item>> items = new HashMap<>();
        jdbc.query("SELECT * FROM sales_order_items WHERE company_id = :companyId AND order_id IN (:ids)"
                        + " ORDER BY position",
                new MapSqlParameterSource("companyId", companyId)
                        .addValue("ids", orders.stream().map(OrderView::id).toList()),
                rs -> {
                    items.computeIfAbsent((UUID) rs.getObject("order_id"), k -> new ArrayList<>())
                            .add(new OrderView.Item((UUID) rs.getObject("id"), (UUID) rs.getObject("item_id"),
                                    rs.getString("name"), rs.getBigDecimal("quantity"),
                                    rs.getBigDecimal("unit_price")));
                });
        orders.forEach(o -> o.items().addAll(items.getOrDefault(o.id(), List.of())));
        return orders;
    }

    /** Número seguinte da empresa; a trava evita dois pedidos com o mesmo número. */
    public int nextNumber(UUID companyId) {
        MapSqlParameterSource p = new MapSqlParameterSource("key", "sales_orders:" + companyId)
                .addValue("companyId", companyId);
        jdbc.queryForList("SELECT pg_advisory_xact_lock(hashtext(:key))", p);
        Integer max = jdbc.queryForObject(
                "SELECT COALESCE(MAX(number), 0) FROM sales_orders WHERE company_id = :companyId", p, Integer.class);
        return (max == null ? 0 : max) + 1;
    }

    public UUID insert(UUID companyId, int number, OrderRequest r, String fulfillment, BigDecimal subtotal,
                       BigDecimal fee, UUID userId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO sales_orders (id, company_id, number, contact_id, customer_name, customer_phone,
                    fulfillment, address, payment_method, paid, subtotal, delivery_fee, total, notes, created_by)
                VALUES (:id, :companyId, :number, :contactId, :name, :phone, :fulfillment, :address, :payment,
                    :paid, :subtotal, :fee, :total, :notes, :userId)
                """, new MapSqlParameterSource("id", id).addValue("companyId", companyId)
                .addValue("number", number).addValue("contactId", r.contactId())
                .addValue("name", r.customerName().trim()).addValue("phone", blank(r.customerPhone()))
                .addValue("fulfillment", fulfillment).addValue("address", blank(r.address()))
                .addValue("payment", blank(r.paymentMethod())).addValue("paid", r.paid())
                .addValue("subtotal", subtotal).addValue("fee", fee).addValue("total", subtotal.add(fee))
                .addValue("notes", blank(r.notes())).addValue("userId", userId));
        int position = 0;
        for (OrderRequest.Item item : r.items()) {
            jdbc.update("""
                    INSERT INTO sales_order_items (order_id, company_id, item_id, name, quantity, unit_price, position)
                    VALUES (:orderId, :companyId, :itemId, :name, :quantity, :price, :position)
                    """, new MapSqlParameterSource("orderId", id).addValue("companyId", companyId)
                    .addValue("itemId", item.itemId()).addValue("name", item.name().trim())
                    .addValue("quantity", item.quantity()).addValue("price", item.unitPrice())
                    .addValue("position", position++));
        }
        return id;
    }

    public void updateStatus(UUID companyId, UUID orderId, String status, String cancelReason) {
        jdbc.update("""
                UPDATE sales_orders SET status = :status, cancel_reason = :reason,
                    status_changed_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP
                WHERE company_id = :companyId AND id = :id
                """, new MapSqlParameterSource("status", status).addValue("reason", cancelReason)
                .addValue("companyId", companyId).addValue("id", orderId));
    }

    public void updatePaid(UUID companyId, UUID orderId, boolean paid) {
        jdbc.update("UPDATE sales_orders SET paid = :paid, updated_at = CURRENT_TIMESTAMP"
                        + " WHERE company_id = :companyId AND id = :id",
                new MapSqlParameterSource("paid", paid).addValue("companyId", companyId).addValue("id", orderId));
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static OrderView order(ResultSet rs, List<OrderView.Item> items) throws SQLException {
        return new OrderView((UUID) rs.getObject("id"), rs.getInt("number"), (UUID) rs.getObject("contact_id"),
                rs.getString("customer_name"), rs.getString("customer_phone"), rs.getString("fulfillment"),
                rs.getString("address"), rs.getString("payment_method"), rs.getBoolean("paid"),
                rs.getString("status"), rs.getBigDecimal("subtotal"), rs.getBigDecimal("delivery_fee"),
                rs.getBigDecimal("total"), rs.getString("notes"), rs.getString("cancel_reason"),
                time(rs.getTimestamp("created_at")), time(rs.getTimestamp("status_changed_at")), items);
    }

    private static java.time.LocalDateTime time(Timestamp t) {
        return t == null ? null : t.toLocalDateTime();
    }
}
