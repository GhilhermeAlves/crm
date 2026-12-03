package com.becommerce.crm.sales.scheduling.application.service;

import com.becommerce.crm.sales.scheduling.infrastructure.persistence.AgendaSettingsJpaEntity;
import com.becommerce.crm.sales.scheduling.infrastructure.persistence.AgendaSettingsJpaRepository;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Se a empresa atende em feriados nacionais (ajuste da agenda). Usa o tenant de
 * quem chama; sem tenant, abre e fecha o da empresa. Em falha, assume o padrão
 * (fecha em feriados).
 */
@Component
public class HolidayPolicy {

    private static final Logger log = LoggerFactory.getLogger(HolidayPolicy.class);

    private final AgendaSettingsJpaRepository repository;

    public HolidayPolicy(AgendaSettingsJpaRepository repository) {
        this.repository = repository;
    }

    public boolean openOnHolidays(UUID companyId) {
        boolean ownsTenant = !TenantContext.hasCompanyId();
        if (ownsTenant) {
            TenantContext.setCompanyId(companyId);
        }
        try {
            return repository.findById(companyId).map(AgendaSettingsJpaEntity::isOpenOnHolidays).orElse(false);
        } catch (RuntimeException e) {
            log.warn("Falha ao ler open_on_holidays (company={}): {}", companyId, e.getMessage());
            return false;
        } finally {
            if (ownsTenant) {
                TenantContext.setCompanyId(null);
            }
        }
    }
}
