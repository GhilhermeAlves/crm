package com.becommerce.crm.communication.omnichannel.application.port.input;

import com.becommerce.crm.communication.omnichannel.application.dto.OutboundFile;
import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationDetailResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationEventResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxFilter;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxListResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxMessageHit;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxMessageQuery;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ResolveRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.TicketResponse;

import com.becommerce.crm.shared.application.dto.PageResponse;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Inbox omnichannel: conversas, mensagens e envio (FASE 7/8/9/11; layout ClickMassa). */
public interface OmnichannelInboxUseCase {

    /** Lista com filtros (aba, busca, canal) e as contagens por aba. */
    InboxListResponse listConversations(UUID companyId, UUID userId, InboxFilter filter, int page, int pageSize);

    /** Pesquisa dentro das mensagens de uma conversa (mínimo de 2 caracteres). */
    java.util.List<com.becommerce.crm.communication.omnichannel.application.dto.MessageSearchResult> searchMessages(
            UUID companyId, UUID conversationId, String text);

    /** Busca nas mensagens de todas as conversas; texto com menos de 2 letras não traz nada. */
    PageResponse<InboxMessageHit> searchAllMessages(UUID companyId, UUID userId, InboxMessageQuery query,
                                                    int page, int pageSize);

    ConversationDetailResponse getConversation(UUID companyId, UUID conversationId, int page, int pageSize);

    /** Envio pela equipe, pela fila (responde PENDING); {@code senderName} é o nome do atendente mostrado na bolha. */
    MessageResponse send(UUID companyId, UUID conversationId, String body, String senderName);

    default MessageResponse send(UUID companyId, UUID conversationId, String body) {
        return send(companyId, conversationId, body, null);
    }

    /** Tenta de novo uma mensagem que falhou. Repetir a chamada não gera outro envio. */
    MessageResponse retry(UUID companyId, UUID conversationId, UUID messageId);

    void markRead(UUID companyId, UUID conversationId);

    /** Um humano assume a conversa: vira dono dela e a IA autônoma fica suspensa (Sprint 3). */
    ConversationResponse takeover(UUID companyId, UUID conversationId, Actor actor);

    /** Restabelece o atendimento automático (Sprint 3); a conversa fica sem dono. */
    ConversationResponse release(UUID companyId, UUID conversationId, Actor actor);

    /** Aceitar a conversa da fila: o usuário vira dono e o modo passa a humano. */
    ConversationResponse accept(UUID companyId, UUID conversationId, Actor actor);

    /** Finalizar: a conversa vai para Finalizadas e o protocolo é fechado. {@code request} nulo = sem motivo. */
    ConversationResponse resolve(UUID companyId, UUID conversationId, ResolveRequest request, Actor actor);

    /** Protocolos da conversa, do mais novo para o mais antigo. */
    List<TicketResponse> listTickets(UUID companyId, UUID conversationId);

    /** Mover a conversa para outra fila; {@code queueId} nulo = Geral. */
    ConversationResponse moveToQueue(UUID companyId, UUID conversationId, UUID queueId, Actor actor);

    /** Adiar a conversa até {@code until}. */
    ConversationResponse snooze(UUID companyId, UUID conversationId, LocalDateTime until, Actor actor);

    /** Encaminhar para outra pessoa ativa da mesma empresa. */
    ConversationResponse assign(UUID companyId, UUID conversationId, UUID userId, Actor actor);

    /** Tirar o responsável; a conversa volta para Aguardando. */
    ConversationResponse unassign(UUID companyId, UUID conversationId, Actor actor);

    /** Voltar para Aguardando, mesmo finalizada, em espera ou com o assistente. */
    ConversationResponse setPending(UUID companyId, UUID conversationId, Actor actor);

    ConversationResponse markUnread(UUID companyId, UUID conversationId, Actor actor);

    /** O assistente esquece a conversa até aqui e recomeça do zero. */
    ConversationResponse restartAi(UUID companyId, UUID conversationId, Actor actor);

    /** Fixar ou soltar a conversa no topo da lista de quem pede; os outros não veem. */
    void setPinned(UUID companyId, UUID conversationId, UUID userId, boolean pinned);

    /** Registro do que aconteceu na conversa, do mais antigo para o mais novo. */
    List<ConversationEventResponse> listEvents(UUID companyId, UUID conversationId);

    /** Pessoas que podem receber uma conversa. */
    List<AgentOption> listAgents(UUID companyId);

    /** Envia um arquivo pela fila, com as mesmas regras do texto. */
    MessageResponse sendMedia(UUID companyId, UUID conversationId, OutboundFile file, Actor actor);
}
