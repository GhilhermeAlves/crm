package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.sales.pipeline.application.dto.OpportunityReason;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityReasonRepository;
import com.becommerce.crm.sales.pipeline.domain.ReasonKind;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineConflictException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Motivos de ganho e de perda da empresa. */
@Service
public class OpportunityReasonService {

    static final Map<ReasonKind, List<String>> DEFAULTS = Map.of(
            ReasonKind.WON, List.of("Preço e condições", "Confiança na equipe", "Indicação", "Rapidez no atendimento"),
            ReasonKind.LOST, List.of("Preço acima do orçamento", "Fechou com outra empresa", "Cliente não respondeu",
                    "Desistiu por enquanto", "Não atendemos o que precisava"));

    private final OpportunityReasonRepository reasons;

    public OpportunityReasonService(OpportunityReasonRepository reasons) {
        this.reasons = reasons;
    }

    /** Na primeira consulta da empresa, cria os motivos iniciais. */
    @Transactional
    public List<OpportunityReason> list(UUID companyId, ReasonKind kind) {
        return inTenant(companyId, () -> {
            if (!reasons.existsAny(companyId)) {
                DEFAULTS.forEach((type, names) -> names.forEach(name -> reasons.add(companyId, type, name)));
            }
            return reasons.findActive(companyId, kind);
        });
    }

    @Transactional
    public OpportunityReason create(UUID companyId, ReasonKind kind, String name) {
        return inTenant(companyId, () -> reasons.add(companyId, kind, name.trim()).orElseThrow(() -> taken(name)));
    }

    @Transactional
    public OpportunityReason rename(UUID companyId, ReasonKind kind, UUID id, String name) {
        String clean = name.trim();
        return inTenant(companyId, () -> {
            require(companyId, kind, id);
            if (reasons.existsOtherActive(companyId, kind, clean, id)) {
                throw taken(name);
            }
            reasons.rename(companyId, kind, id, clean);
            return new OpportunityReason(id, clean);
        });
    }

    /** Só desativa: as oportunidades concluídas continuam com o motivo. */
    @Transactional
    public void delete(UUID companyId, ReasonKind kind, UUID id) {
        inTenant(companyId, () -> {
            require(companyId, kind, id);
            reasons.deactivate(companyId, id);
            return null;
        });
    }

    private void require(UUID companyId, ReasonKind kind, UUID id) {
        reasons.findActive(companyId, kind, id)
                .orElseThrow(() -> new PipelineValidationException("Este motivo não existe mais."));
    }

    private static PipelineConflictException taken(String name) {
        return new PipelineConflictException("Já existe o motivo \"" + name.trim() + "\".");
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
