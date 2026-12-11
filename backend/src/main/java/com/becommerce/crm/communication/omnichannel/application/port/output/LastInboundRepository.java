package com.becommerce.crm.communication.omnichannel.application.port.output;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/** Última mensagem recebida do cliente: é ela que abre a janela de 24h. */
public interface LastInboundRepository {

    Optional<LocalDateTime> findByConversation(UUID companyId, UUID conversationId);

    /** Pelo fim do número, para não depender de código do país nem do nono dígito. */
    Optional<LocalDateTime> findByPhone(UUID companyId, UUID channelId, String phone);
}
