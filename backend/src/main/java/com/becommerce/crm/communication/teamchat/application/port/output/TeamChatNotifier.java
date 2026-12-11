package com.becommerce.crm.communication.teamchat.application.port.output;

import java.util.Collection;
import java.util.UUID;

/** Avisa as telas abertas dos participantes, depois do commit. Nunca falha nem atrasa a operação. */
public interface TeamChatNotifier {

    void changed(UUID companyId, UUID chatId, Collection<UUID> userIds);
}
