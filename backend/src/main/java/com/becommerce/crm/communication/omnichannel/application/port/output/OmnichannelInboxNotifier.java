package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.domain.ChannelType;

import java.util.UUID;

/**
 * Avisa a equipe da empresa (central de notificações) que uma conversa do
 * WhatsApp/Instagram recebeu mensagem nova. Falhas não devem interromper o webhook.
 */
public interface OmnichannelInboxNotifier {

    void notifyNewInbound(UUID companyId, UUID conversationId, ChannelType channelType, String fromPhone, String body);

    /** Mensagem programada que não saiu: avisa quem programou. */
    void notifyScheduleFailed(UUID companyId, UUID conversationId, UUID userId, String reason);

    /** Prazo em atenção ou vencido: avisa o responsável. Sem ele, avisa a equipe toda, só no vencido. */
    void notifyDeadline(UUID companyId, UUID conversationId, UUID assigneeId, String customer, String target,
                        boolean critical);

    /** O agente de IA identificou um robô/resposta automática e colocou o número na lista de ignorados. */
    void notifyAutomatedSenderIgnored(UUID companyId, UUID conversationId, String phone, String reason);

    /**
     * O agente de IA deixou a conversa com a equipe (não parece cliente ou pode ser um
     * robô) e parou de responder nela por {@code pauseDays} dias.
     */
    void notifyHandedToTeam(UUID companyId, UUID conversationId, String phone, String reason, long pauseDays);
}
