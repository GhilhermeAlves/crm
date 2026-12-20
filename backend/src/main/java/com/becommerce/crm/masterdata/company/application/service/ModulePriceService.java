package com.becommerce.crm.masterdata.company.application.service;

import com.becommerce.crm.masterdata.company.application.port.output.ModulePriceRepository;
import com.becommerce.crm.masterdata.company.domain.CompanyModule;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Valores da vitrine do convite, cadastrados como produtos no Catálogo da empresa que convida
 * (decisão de 2026-12-19): código {@code MODULO-FINANCE}, {@code MODULO-AI_AGENT}... e, para trocar
 * o valor padrão do plano, {@code PLANO-STARTER}... Sem item ativo, a vitrine mostra "Sob consulta".
 */
@Service
public class ModulePriceService {

    public static final String MODULE_PREFIX = "MODULO-";
    public static final String PLAN_PREFIX = "PLANO-";

    private final ModulePriceRepository repository;

    public ModulePriceService(ModulePriceRepository repository) {
        this.repository = repository;
    }

    /** Valores do catálogo da empresa {@code catalogCompanyId}: módulos e planos. */
    public CatalogPrices pricesOf(UUID catalogCompanyId) {
        UUID previous = TenantContext.getCompanyId();
        try {
            TenantContext.setCompanyId(catalogCompanyId);
            Map<String, Integer> raw = repository.findCatalogPrices(catalogCompanyId);
            Map<CompanyModule, Integer> modules = new EnumMap<>(CompanyModule.class);
            raw.forEach((code, cents) -> {
                if (code.startsWith(MODULE_PREFIX)) {
                    try {
                        modules.put(CompanyModule.valueOf(code.substring(MODULE_PREFIX.length())), cents);
                    } catch (IllegalArgumentException ignored) {
                        // código que não é de módulo: fica só no catálogo
                    }
                }
            });
            return new CatalogPrices(modules, raw);
        } finally {
            if (previous == null) {
                TenantContext.clearCompanyId();
            } else {
                TenantContext.setCompanyId(previous);
            }
        }
    }

    /** Módulos com item no catálogo e os códigos brutos (para o valor do plano). */
    public record CatalogPrices(Map<CompanyModule, Integer> modules, Map<String, Integer> codes) {

        /** Valor do plano no catálogo ({@code PLANO-STARTER}); nulo quando não cadastrado. */
        public Integer plan(String plan) {
            return plan == null ? null : codes.get(PLAN_PREFIX + plan.toUpperCase(Locale.ROOT));
        }

        public boolean hasPlan(String plan) {
            return plan != null && codes.containsKey(PLAN_PREFIX + plan.toUpperCase(Locale.ROOT));
        }
    }
}
