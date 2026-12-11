package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.CloseReasonResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.CloseReasonRepository;
import com.becommerce.crm.communication.omnichannel.domain.CloseReasonConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Motivos de finalização da empresa. */
@Service
public class CloseReasonService {

    static final List<String> DEFAULTS = List.of("Atendimento concluído", "Venda realizada",
            "Cliente não respondeu", "Sem interesse", "Engano ou spam");

    private final CloseReasonRepository reasons;

    public CloseReasonService(CloseReasonRepository reasons) {
        this.reasons = reasons;
    }

    /** Na primeira consulta da empresa, cria os motivos iniciais. */
    @Transactional
    public List<CloseReasonResponse> list(UUID companyId) {
        return inTenant(companyId, () -> {
            if (!reasons.existsAny(companyId)) {
                DEFAULTS.forEach(name -> reasons.add(companyId, name));
            }
            return reasons.findActive(companyId);
        });
    }

    @Transactional
    public CloseReasonResponse create(UUID companyId, String name) {
        String clean = name.trim();
        return inTenant(companyId, () -> reasons.add(companyId, clean)
                .orElseThrow(() -> new CloseReasonConflictException(clean)));
    }

    @Transactional
    public CloseReasonResponse rename(UUID companyId, UUID id, String name) {
        String clean = name.trim();
        return inTenant(companyId, () -> {
            require(companyId, id);
            if (reasons.existsOtherActive(companyId, clean, id)) {
                throw new CloseReasonConflictException(clean);
            }
            reasons.rename(companyId, id, clean);
            return new CloseReasonResponse(id, clean);
        });
    }

    /** Só desativa: os protocolos antigos continuam mostrando o motivo. */
    @Transactional
    public void delete(UUID companyId, UUID id) {
        inTenant(companyId, () -> {
            require(companyId, id);
            reasons.deactivate(companyId, id);
            return null;
        });
    }

    private void require(UUID companyId, UUID id) {
        reasons.findActive(companyId, id).orElseThrow(() -> new OmnichannelNotFoundException(id, "Motivo"));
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
