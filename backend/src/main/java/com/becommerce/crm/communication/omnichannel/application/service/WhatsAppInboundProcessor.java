package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.shared.integration.IntegrationEvents;
import com.becommerce.crm.shared.integration.IntegrationEvent;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.event.WhatsAppAutoAiEvent;
import com.becommerce.crm.communication.omnichannel.application.event.WhatsAppInboundEvent;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.sales.pipeline.application.service.LeadEntryService;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Consumer lógico da fila {@code crm.whatsapp.inbound} (Sprint 23). Executa
 * FORA do request HTTP do webhook (que agora apenas persiste e publica).
 *
 * <p>Responsabilidade única: revalidar o estado da conversa e DECIDIR o próximo
 * passo. Sempre reexecutado sob o TenantContext da empresa do evento
 * (nunca confia em ThreadLocal/request anterior) e limpo em {@code finally}.
 *
 * <ul>
 *   <li>evento inválido / sem {@code companyId} → rejeita com segurança (log, sem retry);</li>
 *   <li>conversa inexistente ou de outra empresa → log + descarte;</li>
 *   <li>{@code ConversationMode.HUMAN} → NÃO publica evento de IA (preserva Human Takeover);</li>
 *   <li>caso contrário → publica {@link WhatsAppAutoAiEvent}.
 * </ul>
 */
@Service
public class WhatsAppInboundProcessor {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppInboundProcessor.class);

    private final OmnichannelConversationRepository conversationRepository;
    private final WhatsAppEventPublisher eventPublisher;
    private final OmnichannelChannelRepository channelRepository;
    private final OmnichannelMessageRepository messageRepository;
    private final MessageMediaService mediaService;
    private final LeadEntryService leadEntry;
    private final WhatsAppProfileService profile;

    public WhatsAppInboundProcessor(OmnichannelConversationRepository conversationRepository,
                                    WhatsAppEventPublisher eventPublisher,
                                    OmnichannelChannelRepository channelRepository,
                                    OmnichannelMessageRepository messageRepository,
                                    MessageMediaService mediaService,
                                    LeadEntryService leadEntry,
                                    WhatsAppProfileService profile) {
        this.leadEntry = leadEntry;
        this.profile = profile;
        this.channelRepository = channelRepository;
        this.messageRepository = messageRepository;
        this.mediaService = mediaService;
        this.conversationRepository = conversationRepository;
        this.eventPublisher = eventPublisher;
    }

    private ChannelFlowOrchestrator flowOrchestrator;

    /** Opcional (testes antigos não o informam): sem ele, a IA responde como antes. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setFlowOrchestrator(ChannelFlowOrchestrator flowOrchestrator) {
        this.flowOrchestrator = flowOrchestrator;
    }

    public void execute(WhatsAppInboundEvent event) {
        if (event == null || event.companyId() == null || event.conversationId() == null
                || event.messageId() == null) {
            log.warn("[WHATSAPP][INBOUND] evento inválido; rejeitado com segurança");
            return;
        }
        UUID companyId = event.companyId();
        TenantContext.setCompanyId(companyId);
        try {
            Conversation conversation = conversationRepository.findById(event.conversationId()).orElse(null);
            if (conversation == null || !conversation.getCompanyId().equals(companyId)) {
                log.warn("[WHATSAPP][INBOUND] eventId={} companyId={} conversationId={} não encontrada; descartando",
                        event.eventId(), companyId, event.conversationId());
                return;
            }
            // Antes de decidir quem atende: o arquivo fica guardado também no atendimento por pessoas.
            messageRepository.findById(event.messageId()).ifPresent(message ->
                    channelRepository.findById(conversation.getChannelId())
                            .ifPresent(channel -> mediaService.keepReceived(channel, message)));
            enterFunnel(event, conversation);
            IntegrationEvents.emit(companyId, "message.received", IntegrationEvents.data("conversationId", conversation.getId(),
                    "messageId", event.messageId(), "from", event.from(), "senderName", event.senderName(),
                    "text", event.body()), IntegrationEvent.Scope.channel(conversation.getChannelId(), null));
            // A entrada no funil liga o contato à conversa: relê para pegar o contato.
            conversationRepository.findById(event.conversationId()).ifPresent(current ->
                    channelRepository.findById(current.getChannelId()).ifPresent(channel ->
                            profile.firstMessage(companyId, current, channel, event.senderName())));
            if (conversation.isInHumanMode()) {
                log.info("[WHATSAPP][INBOUND] eventId={} companyId={} conversationId={} HUMAN; IA não acionada",
                        event.eventId(), companyId, event.conversationId());
                return;
            }
            if (flowOrchestrator != null) {
                Conversation current = conversationRepository.findById(event.conversationId()).orElse(conversation);
                var channel = channelRepository.findById(current.getChannelId()).orElse(null);
                var decision = flowOrchestrator.beforeAi(companyId, current, channel);
                TenantContext.setCompanyId(companyId);
                if (decision != ChannelFlowOrchestrator.Decision.AI) {
                    log.info("[WHATSAPP][INBOUND] eventId={} companyId={} conversationId={} {}; IA não acionada",
                            event.eventId(), companyId, event.conversationId(), decision);
                    return;
                }
            }
            eventPublisher.publishAutoAi(WhatsAppAutoAiEvent.of(companyId, event.conversationId(),
                    event.messageId(), event.from(), event.body(), event.senderName()));
            log.info("[WHATSAPP][INBOUND] eventId={} companyId={} conversationId={} roteado para IA",
                    event.eventId(), companyId, event.conversationId());
        } finally {
            TenantContext.clear();
        }
    }

    /** Antes da IA, que também pode cadastrar o lead. Falhar aqui não pode impedir o atendimento. */
    private void enterFunnel(WhatsAppInboundEvent event, Conversation conversation) {
        if (conversation.isGroup()) {
            return;
        }
        try {
            channelRepository.findById(conversation.getChannelId()).ifPresent(channel ->
                    leadEntry.messageReceived(event.companyId(), conversation.getId(), channel, event.senderName(),
                            event.body()));
        } catch (RuntimeException e) {
            log.warn("[FUNIL][ENTRADA] eventId={} companyId={} falhou: {}", event.eventId(), event.companyId(),
                    e.getMessage());
        } finally {
            TenantContext.setCompanyId(event.companyId());
        }
    }
}
