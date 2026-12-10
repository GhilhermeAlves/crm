package com.becommerce.crm.communication.omnichannel.application.port.input;

import com.becommerce.crm.communication.omnichannel.application.dto.QueueResponse;

import java.util.List;
import java.util.UUID;

/** Cadastro de filas (setores) do Inbox. */
public interface OmnichannelQueueUseCase {

    List<QueueResponse> list(UUID companyId);

    QueueResponse create(UUID companyId, String name);

    QueueResponse rename(UUID companyId, UUID queueId, String name);

    /** Apaga a fila; as conversas dela voltam para Geral. */
    void delete(UUID companyId, UUID queueId);
}
