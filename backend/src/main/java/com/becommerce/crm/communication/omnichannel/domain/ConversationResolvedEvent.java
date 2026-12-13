package com.becommerce.crm.communication.omnichannel.domain;

import java.util.UUID;

/**
 * Publicado quando um atendimento é resolvido (encerrado). Consumido depois do
 * commit, por exemplo, pela nota automática da IA ao encerrar.
 */
public record ConversationResolvedEvent(UUID companyId, UUID conversationId, UUID actorUserId) {
}
