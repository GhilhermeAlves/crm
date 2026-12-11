package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.application.dto.CloseReasonResponse;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CloseReasonRepository {

    /** A empresa já teve algum motivo, mesmo que desativado. */
    boolean existsAny(UUID companyId);

    List<CloseReasonResponse> findActive(UUID companyId);

    Optional<CloseReasonResponse> findActive(UUID companyId, UUID id);

    /** Cria ou reativa o motivo com esse nome. Vazio se já existe um ativo. */
    Optional<CloseReasonResponse> add(UUID companyId, String name);

    boolean existsOtherActive(UUID companyId, String name, UUID exceptId);

    void rename(UUID companyId, UUID id, String name);

    void deactivate(UUID companyId, UUID id);
}
