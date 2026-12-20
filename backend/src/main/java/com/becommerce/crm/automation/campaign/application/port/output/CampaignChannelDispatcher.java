package com.becommerce.crm.automation.campaign.application.port.output;

import java.util.UUID;

/**
 * Abstração de despacho por canal (PLAN.md seção 6). A campanha NÃO conhece o
 * provider: implementações declaram suporte via {@link #supports(String)} e a
 * execução escolhe a primeira compatível com o channel_type da campanha.
 */
public interface CampaignChannelDispatcher {

    boolean supports(String channelType);

    SendResult send(SendCommand command);

    /** {@code recipientId} identifica o contato (usado pelo e-mail, que escreve por pessoa); null no WhatsApp legado. */
    record SendCommand(UUID companyId, UUID providerChannelId, String to, String body, UUID recipientId) {
        public SendCommand(UUID companyId, UUID providerChannelId, String to, String body) {
            this(companyId, providerChannelId, to, body, null);
        }
    }

    record SendResult(String externalMessageId) {}

    class DispatchException extends RuntimeException {
        public DispatchException(String message) {
            super(message);
        }
    }
}
