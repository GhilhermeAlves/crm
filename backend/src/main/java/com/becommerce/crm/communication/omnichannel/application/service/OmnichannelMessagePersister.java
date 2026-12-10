package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Persistência do ciclo de vida da mensagem enviada (Sprint 16).
 *
 * <p>Cada transição roda em transação própria ({@code REQUIRES_NEW}), seguindo o
 * padrão de {@code WorkflowActionRunner}: o registro sobrevive a um rollback da
 * operação principal.
 */
@Component
public class OmnichannelMessagePersister {

    /** Depois disso a mensagem não sai mais sozinha: vira falha e a equipe decide se reenvia. */
    static final Duration AUTO_SEND_WINDOW = Duration.ofMinutes(15);

    private final OmnichannelMessageRepository messageRepository;
    private final OmnichannelConversationRepository conversationRepository;
    private final TicketService ticketService;

    public OmnichannelMessagePersister(OmnichannelMessageRepository messageRepository,
                                       OmnichannelConversationRepository conversationRepository,
                                       TicketService ticketService) {
        this.ticketService = ticketService;
        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Message persistPending(Message message) {
        return messageRepository.save(message);
    }

    /** Reserva a mensagem para envio; {@code false} se outro consumidor já a reservou. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean claimForSend(UUID companyId, UUID messageId) {
        return messageRepository.claimForSend(companyId, messageId, LocalDateTime.now());
    }

    /**
     * Reserva a próxima mensagem da equipe na conversa, da mais antiga para a mais
     * nova. Vazio se não há nenhuma ou se a primeira ainda está sendo enviada: quem
     * a envia pega as seguintes, e assim a ordem é mantida.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<Message> claimNextFromTeam(UUID companyId, UUID conversationId) {
        LocalDateTime now = LocalDateTime.now();
        return messageRepository.findFirstPendingFromTeam(companyId, conversationId, now.minus(AUTO_SEND_WINDOW))
                .filter(m -> messageRepository.claimForSend(companyId, m.getId(), now));
    }

    /** Devolve à fila uma mensagem que falhou; {@code false} se ela não está mais em falha. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean requeueFailed(UUID companyId, UUID messageId) {
        return messageRepository.requeueFailed(companyId, messageId, LocalDateTime.now());
    }

    /** Marca como falha a mensagem presa, se nenhum consumidor a reservou depois de {@code claimedBefore}. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean expirePending(UUID companyId, UUID messageId, LocalDateTime claimedBefore, String error) {
        return messageRepository.expirePending(companyId, messageId, claimedBefore, error, LocalDateTime.now());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSent(UUID messageId, UUID conversationId, String externalMessageId) {
        messageRepository.findById(messageId).ifPresent(m -> {
            m.markSent(externalMessageId);
            messageRepository.save(m);
            ticketService.messageSent(m, m.getSentAt());
        });
        touchConversation(conversationId);
    }

    /** Falha não é resposta: a conversa continua esperando e a 1ª resposta não é preenchida. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(UUID messageId, UUID conversationId, String error) {
        messageRepository.findById(messageId).ifPresent(m -> {
            m.markStatus(MessageStatus.FAILED, error);
            messageRepository.save(m);
        });
    }

    private void touchConversation(UUID conversationId) {
        conversationRepository.findById(conversationId).ifPresent(c -> {
            c.touch(LocalDateTime.now(), false);
            conversationRepository.save(c);
        });
    }

    /** Grava a mensagem e o arquivo dela juntos: sem o arquivo, a mensagem não pode entrar na fila. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Message persistPending(Message message, Consumer<Message> withFile) {
        Message saved = messageRepository.save(message);
        withFile.accept(saved);
        return saved;
    }
}
