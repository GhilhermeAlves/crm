package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.MonitorArrivalResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.MonitorSummaryResponse;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Leituras do painel ao vivo, com as mesmas regras das abas da caixa de entrada. */
public interface MonitorRepository {

    /** Sem a contagem de pessoas. */
    MonitorSummaryResponse summary(UUID companyId, LocalDateTime now);

    /** Conversas em atendimento humano, quem espera há mais tempo primeiro. */
    List<ConversationResponse> activeConversations(UUID companyId, LocalDateTime now, int limit);

    /** Protocolos abertos no dia, do mais novo para o mais antigo. */
    List<MonitorArrivalResponse> arrivals(UUID companyId, LocalDateTime now, int limit);
}
