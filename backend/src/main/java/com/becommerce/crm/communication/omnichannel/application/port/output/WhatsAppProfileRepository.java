package com.becommerce.crm.communication.omnichannel.application.port.output;

import java.util.UUID;

/** Nome e foto do contato vindos do canal (WhatsApp). */
public interface WhatsAppProfileRepository {

    /** {@code true} quando esta é a única mensagem recebida da conversa até agora. */
    boolean isFirstInbound(UUID companyId, UUID conversationId);

    /** Grava a foto só se o contato ainda não tem uma. */
    void setAvatarIfMissing(UUID companyId, UUID contactId, String avatarUrl);

    /** Troca o nome provisório ("Contato 55…", só números ou vazio) pelo nome do perfil. */
    void setNameIfPlaceholder(UUID companyId, UUID contactId, String firstName, String lastName);
}
