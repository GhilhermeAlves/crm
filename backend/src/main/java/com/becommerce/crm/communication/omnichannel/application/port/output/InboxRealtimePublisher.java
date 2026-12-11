package com.becommerce.crm.communication.omnichannel.application.port.output;

import java.util.UUID;

/** Avisa as telas abertas de que algo mudou. Nunca falha nem atrasa a operação. */
public interface InboxRealtimePublisher {

    enum Change {
        MESSAGE_NEW("message.new"),
        MESSAGE_STATUS("message.status"),
        CONVERSATION_UPDATED("conversation.updated");

        private final String code;

        Change(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }
    }

    /**
     * Dentro de uma transação, o aviso só sai depois do commit (e não sai se houver
     * rollback). {@code conversationId} nulo = a mudança não diz de qual conversa é.
     */
    void publish(UUID companyId, UUID conversationId, Change change);
}
