package com.becommerce.crm.communication.omnichannel.application.dto;

import java.time.LocalDateTime;

/**
 * Indicadores do painel ao vivo. {@code waiting} é a aba Aguardando; {@code customerWaiting} e
 * {@code answered} são as conversas com responsável, conforme quem falou por último. A espera média
 * vai até a primeira resposta, de uma pessoa ou da IA. Contatos ignorados ficam de fora. Médias
 * nulas = nada para medir hoje.
 */
public record MonitorSummaryResponse(long waiting, long overdue, long windowClosing, long customerWaiting,
                                     long answered, LocalDateTime longestWaitSince, long resolvedToday,
                                     Long averageWaitSeconds, Long averageHandleSeconds, long messagesLastHour,
                                     long online, long paused) {

    public MonitorSummaryResponse withPeople(long online, long paused) {
        return new MonitorSummaryResponse(waiting, overdue, windowClosing, customerWaiting, answered,
                longestWaitSince, resolvedToday, averageWaitSeconds, averageHandleSeconds, messagesLastHour,
                online, paused);
    }
}
