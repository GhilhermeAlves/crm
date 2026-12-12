package com.becommerce.crm.masterdata.catalog.infrastructure.persistence;

import com.becommerce.crm.masterdata.catalog.application.dto.ProductDetails;
import com.becommerce.crm.masterdata.catalog.application.port.output.ProductDetailsRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ProductDetailsRepositoryImpl implements ProductDetailsRepository {

    private static final TypeReference<List<ProductDetails.Option>> OPTIONS = new TypeReference<>() {};

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;

    public ProductDetailsRepositoryImpl(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<ProductDetails> find(UUID companyId, UUID itemId) {
        return load(companyId, itemId).stream().findFirst();
    }

    @Override
    public List<ProductDetails> findAll(UUID companyId) {
        return load(companyId, null);
    }

    /** Detalhes e variações; produto só com variações (sem linha de detalhe) também aparece. */
    private List<ProductDetails> load(UUID companyId, UUID itemId) {
        String filter = itemId == null ? "" : " AND item_id = :itemId";
        MapSqlParameterSource params = new MapSqlParameterSource("companyId", companyId).addValue("itemId", itemId);
        Map<UUID, List<ProductDetails.Variant>> variants = new HashMap<>();
        jdbc.query("SELECT * FROM catalog_item_variants WHERE company_id = :companyId" + filter
                + " ORDER BY item_id, position", params, rs -> {
            variants.computeIfAbsent((UUID) rs.getObject("item_id"), k -> new ArrayList<>()).add(variant(rs));
        });
        Map<UUID, ProductDetails> result = new LinkedHashMap<>();
        jdbc.query("SELECT * FROM catalog_item_details WHERE company_id = :companyId" + filter, params, rs -> {
            UUID id = (UUID) rs.getObject("item_id");
            result.put(id, new ProductDetails(id, (UUID) rs.getObject("photo_id"), rs.getString("barcode"),
                    rs.getBoolean("track_stock"), rs.getBoolean("show_in_store"), options(rs.getString("options")),
                    variants.getOrDefault(id, List.of())));
        });
        variants.forEach((id, list) -> result.computeIfAbsent(id, k -> {
            return new ProductDetails(k, null, null, false, true, List.of(), list);
        }));
        return new ArrayList<>(result.values());
    }

    @Override
    public void save(UUID companyId, ProductDetails d) {
        MapSqlParameterSource params = new MapSqlParameterSource("companyId", companyId)
                .addValue("itemId", d.itemId()).addValue("photoId", d.photoId()).addValue("barcode", d.barcode())
                .addValue("trackStock", d.trackStock()).addValue("showInStore", d.showInStore())
                .addValue("options", write(d.options()));
        jdbc.update("""
                INSERT INTO catalog_item_details (item_id, company_id, photo_id, barcode, track_stock,
                    show_in_store, options)
                VALUES (:itemId, :companyId, :photoId, :barcode, :trackStock, :showInStore, CAST(:options AS jsonb))
                ON CONFLICT (item_id) DO UPDATE SET photo_id = EXCLUDED.photo_id, barcode = EXCLUDED.barcode,
                    track_stock = EXCLUDED.track_stock, show_in_store = EXCLUDED.show_in_store,
                    options = EXCLUDED.options, updated_at = CURRENT_TIMESTAMP
                """, params);
        jdbc.update("DELETE FROM catalog_item_variants WHERE company_id = :companyId AND item_id = :itemId", params);
        int position = 0;
        for (ProductDetails.Variant v : d.variants()) {
            jdbc.update("""
                    INSERT INTO catalog_item_variants (id, item_id, company_id, name, sku, price, stock, active,
                        position)
                    VALUES (:id, :itemId, :companyId, :name, :sku, :price, :stock, :active, :position)
                    """, new MapSqlParameterSource(params.getValues())
                    .addValue("id", v.id() == null ? UUID.randomUUID() : v.id()).addValue("name", v.name())
                    .addValue("sku", v.sku()).addValue("price", v.price()).addValue("stock", v.stock())
                    .addValue("active", v.active()).addValue("position", position++));
        }
    }

    private static ProductDetails.Variant variant(ResultSet rs) throws SQLException {
        return new ProductDetails.Variant((UUID) rs.getObject("id"), rs.getString("name"), rs.getString("sku"),
                rs.getBigDecimal("price"), (Integer) rs.getObject("stock"), rs.getBoolean("active"));
    }

    private List<ProductDetails.Option> options(String raw) {
        try {
            return raw == null ? List.of() : json.readValue(raw, OPTIONS);
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private String write(List<ProductDetails.Option> options) {
        try {
            return json.writeValueAsString(options);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
