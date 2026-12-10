package com.becommerce.crm.sales.pipeline.application.port.out;

import com.becommerce.crm.sales.pipeline.application.dto.OpportunityReason;
import com.becommerce.crm.sales.pipeline.domain.ReasonKind;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Motivos de ganho e perda da empresa. */
public interface OpportunityReasonRepository {

    boolean existsAny(UUID companyId);

    List<OpportunityReason> findActive(UUID companyId, ReasonKind kind);

    Optional<OpportunityReason> findActive(UUID companyId, ReasonKind kind, UUID id);

    /** Reativa o motivo removido com o mesmo nome. Vazio quando já existe um ativo. */
    Optional<OpportunityReason> add(UUID companyId, ReasonKind kind, String name);

    boolean existsOtherActive(UUID companyId, ReasonKind kind, String name, UUID exceptId);

    void rename(UUID companyId, ReasonKind kind, UUID id, String name);

    void deactivate(UUID companyId, UUID id);
}
