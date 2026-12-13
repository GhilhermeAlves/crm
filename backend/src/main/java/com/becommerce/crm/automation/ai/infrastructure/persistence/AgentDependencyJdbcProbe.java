package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AgentDependencyProbe;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog.Dependency;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Checa no banco as dependências que o CRM já oferece. Shopify, Conexa,
 * SGP/IXC/Hubsoft e Google Review ainda não têm integração: ficam sempre como
 * "falta conectar". Cada checagem é isolada: se uma falhar, só ela conta como
 * não conectada.
 */
@Component
public class AgentDependencyJdbcProbe implements AgentDependencyProbe {

    private static final Logger log = LoggerFactory.getLogger(AgentDependencyJdbcProbe.class);

    private static final Map<Dependency, String> CHECKS = Map.of(
            Dependency.WHATSAPP, "SELECT EXISTS (SELECT 1 FROM omnichannel_channels "
                    + "WHERE company_id = :c AND type = 'WHATSAPP' AND status = 'ACTIVE')",
            Dependency.KNOWLEDGE, "SELECT EXISTS (SELECT 1 FROM ai_knowledge_documents "
                    + "WHERE company_id = :c AND is_active)",
            Dependency.AGENDA, "SELECT EXISTS (SELECT 1 FROM appointment_types WHERE company_id = :c)",
            Dependency.PIPELINE, "SELECT EXISTS (SELECT 1 FROM pipelines WHERE company_id = :c)",
            Dependency.CATALOG, "SELECT EXISTS (SELECT 1 FROM catalog_items WHERE company_id = :c)",
            Dependency.ASAAS, "SELECT EXISTS (SELECT 1 FROM patient_billing_companies "
                    + "WHERE company_id = :c AND enabled)");

    private final NamedParameterJdbcTemplate jdbc;

    public AgentDependencyJdbcProbe(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Set<Dependency> connected(UUID companyId) {
        Set<Dependency> out = EnumSet.noneOf(Dependency.class);
        MapSqlParameterSource params = new MapSqlParameterSource("c", companyId);
        CHECKS.forEach((dependency, sql) -> {
            try {
                if (Boolean.TRUE.equals(jdbc.queryForObject(sql, params, Boolean.class))) {
                    out.add(dependency);
                }
            } catch (RuntimeException e) {
                log.warn("Falha ao checar dependência {} (company={}): {}", dependency, companyId, e.getMessage());
            }
        });
        return out;
    }
}
