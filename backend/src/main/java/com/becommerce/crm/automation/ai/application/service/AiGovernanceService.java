package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AiGovernanceRequest;
import com.becommerce.crm.automation.ai.application.dto.AiGovernanceResponse;
import com.becommerce.crm.automation.ai.application.port.output.AiGovernanceSettingsRepository;
import com.becommerce.crm.automation.ai.domain.AiGovernanceSettings;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Governança do copiloto: liga/desliga a nota no fechamento e mantém as
 * instruções extras compartilhadas aplicadas às sugestões da empresa.
 */
@Service
public class AiGovernanceService {

    private final AiGovernanceSettingsRepository repository;

    public AiGovernanceService(AiGovernanceSettingsRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public AiGovernanceResponse get(UUID companyId) {
        try {
            TenantContext.setCompanyId(companyId);
            return AiGovernanceResponse.from(repository.find(companyId)
                    .orElse(AiGovernanceSettings.defaults(companyId)));
        } finally {
            TenantContext.clear();
        }
    }

    /** Instruções extras para o copiloto (nulo quando não configuradas). */
    @Transactional(readOnly = true)
    public String copilotExtraInstructions(UUID companyId) {
        UUID previous = TenantContext.getCompanyId();
        try {
            TenantContext.setCompanyId(companyId);
            return repository.find(companyId)
                    .map(AiGovernanceSettings::copilotExtraInstructions)
                    .orElse(null);
        } finally {
            restore(previous);
        }
    }

    /** Se a nota no fechamento está habilitada para a empresa. */
    @Transactional(readOnly = true)
    public boolean isRatingEnabled(UUID companyId) {
        UUID previous = TenantContext.getCompanyId();
        try {
            TenantContext.setCompanyId(companyId);
            return repository.find(companyId).map(AiGovernanceSettings::ratingEnabled).orElse(false);
        } finally {
            restore(previous);
        }
    }

    private static void restore(UUID previous) {
        if (previous != null) {
            TenantContext.setCompanyId(previous);
        } else {
            TenantContext.clearCompanyId();
        }
    }

    @Transactional
    public AiGovernanceResponse update(UUID companyId, AiGovernanceRequest request) {
        try {
            TenantContext.setCompanyId(companyId);
            String instructions = request.copilotExtraInstructions() == null
                    || request.copilotExtraInstructions().isBlank()
                    ? null : request.copilotExtraInstructions().strip();
            AiGovernanceSettings saved = repository.save(new AiGovernanceSettings(
                    companyId, Boolean.TRUE.equals(request.ratingEnabled()), instructions, Instant.now()));
            return AiGovernanceResponse.from(saved);
        } finally {
            TenantContext.clear();
        }
    }
}
