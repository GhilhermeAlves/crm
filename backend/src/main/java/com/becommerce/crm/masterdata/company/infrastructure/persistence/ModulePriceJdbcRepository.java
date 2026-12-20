package com.becommerce.crm.masterdata.company.infrastructure.persistence;

import com.becommerce.crm.masterdata.company.application.port.output.ModulePriceRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Repository
public class ModulePriceJdbcRepository implements ModulePriceRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public ModulePriceJdbcRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Roda com o TenantContext da empresa do catálogo (RLS de catalog_items). */
    @Override
    public Map<String, Integer> findCatalogPrices(UUID companyId) {
        Map<String, Integer> prices = new HashMap<>();
        jdbc.query("""
                SELECT upper(sku) AS code, price
                  FROM catalog_items
                 WHERE company_id = :companyId AND active
                   AND (upper(sku) LIKE 'MODULO-%' OR upper(sku) LIKE 'PLANO-%')
                 ORDER BY updated_at
                """, new MapSqlParameterSource("companyId", companyId), rs -> {
            BigDecimal price = rs.getBigDecimal("price");
            prices.put(rs.getString("code").toUpperCase(Locale.ROOT),
                    price == null ? null : price.movePointRight(2).intValue());
        });
        return prices;
    }
}
