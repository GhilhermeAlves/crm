package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.CloseReasonResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.TicketResponse;

import java.time.LocalDateTime;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;

public interface TicketRepository {

    /** Abre um protocolo e devolve o número; vazio se a conversa já tem um aberto. */
    OptionalLong openIfNone(UUID companyId, UUID conversationId, LocalDateTime at);

    void closeOpen(UUID companyId, UUID conversationId, CloseReasonResponse reason, String note, Actor actor,
                   LocalDateTime at);

    /** Do mais novo para o mais antigo. */
    /** Primeira resposta de uma pessoa no protocolo aberto; as seguintes não mudam nada. */
    void markFirstResponse(UUID companyId, UUID conversationId, LocalDateTime at);

    List<TicketResponse> findByConversation(UUID companyId, UUID conversationId, int limit);
}
