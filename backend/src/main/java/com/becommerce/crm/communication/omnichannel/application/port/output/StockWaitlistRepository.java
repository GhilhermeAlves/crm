package com.becommerce.crm.communication.omnichannel.application.port.output;

import java.util.List;
import java.util.UUID;

/** Lista "avise quando chegar" (tabela {@code stock_waitlist}, V222). */
public interface StockWaitlistRepository {

    /** Pedido pendente de aviso: produto, conversa e a quantidade que a pessoa quer (nula = qualquer). */
    record Entry(UUID id, UUID conversationId, Integer quantity) {
    }

    /** Registra (ou atualiza a quantidade do) aviso pendente deste produto nesta conversa. */
    void add(UUID companyId, UUID itemId, UUID conversationId, UUID contactId, Integer quantity);

    List<Entry> pending(UUID companyId, UUID itemId);

    void markNotified(UUID companyId, UUID entryId);
}
