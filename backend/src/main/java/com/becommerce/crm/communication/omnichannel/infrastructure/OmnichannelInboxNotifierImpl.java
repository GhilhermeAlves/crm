package com.becommerce.crm.communication.omnichannel.infrastructure;

import com.becommerce.crm.communication.notification.application.dto.CreateNotificationRequest;
import com.becommerce.crm.communication.notification.application.port.input.NotificationUseCase;
import com.becommerce.crm.communication.notification.domain.NotificationType;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelInboxNotifier;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelInboxQueryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.identity.application.port.output.UserRepository;
import com.becommerce.crm.identity.domain.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Cria uma notificação {@link NotificationType#MESSAGE} para cada usuário ativo
 * da empresa. Roda em transação própria: uma falha aqui não desfaz a mensagem
 * já gravada pelo webhook.
 */
@Component
public class OmnichannelInboxNotifierImpl implements OmnichannelInboxNotifier {

    private static final Logger log = LoggerFactory.getLogger(OmnichannelInboxNotifierImpl.class);
    private static final UUID SYSTEM_ACTOR = new UUID(0L, 0L);
    private static final int PREVIEW_MAX = 120;

    private final UserRepository userRepository;
    private final NotificationUseCase notificationUseCase;

    private OmnichannelInboxQueryRepository inboxQuery;

    @Autowired(required = false)
    void setInboxQuery(OmnichannelInboxQueryRepository inboxQuery) {
        this.inboxQuery = inboxQuery;
    }

    /** Nome curto do agente que atende a conversa ("Ana - Recepção" → "Ana"); sem agente, "A IA". */
    String agentName(UUID companyId, UUID conversationId) {
        String name = null;
        if (inboxQuery != null && conversationId != null) {
            try {
                name = inboxQuery.findById(companyId, conversationId, java.time.LocalDateTime.now())
                        .map(ConversationResponse::agentName).orElse(null);
            } catch (RuntimeException e) {
                log.warn("Agente da conversa indisponível para o aviso (company={}): {}", companyId, e.getMessage());
            }
        }
        return shortName(name);
    }

    static String shortName(String name) {
        if (name == null || name.isBlank()) {
            return "A IA";
        }
        String s = name.strip();
        for (String sep : new String[] {" · ", " - ", " – ", " — "}) {
            int i = s.indexOf(sep);
            if (i > 0) {
                return s.substring(0, i).strip();
            }
        }
        return s;
    }

    public OmnichannelInboxNotifierImpl(UserRepository userRepository, NotificationUseCase notificationUseCase) {
        this.userRepository = userRepository;
        this.notificationUseCase = notificationUseCase;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyNewInbound(UUID companyId, UUID conversationId, ChannelType channelType, String fromPhone,
                                 String body) {
        boolean instagram = channelType == ChannelType.INSTAGRAM;
        String title = instagram ? "Nova mensagem no Instagram" : "Nova mensagem no WhatsApp";
        String text = (instagram ? "Instagram" : formatPhone(fromPhone)) + ": " + preview(body);
        String metadata = "{\"conversationId\":\"" + conversationId + "\"}";
        for (User user : userRepository.findAllByCompanyId(companyId)) {
            if (user.getStatus() == null || !user.getStatus().isActive()) {
                continue;
            }
            notificationUseCase.create(companyId,
                    new CreateNotificationRequest(user.getId(), NotificationType.MESSAGE, title, text, metadata),
                    SYSTEM_ACTOR);
        }
        log.info("[WHATSAPP][NOTIFY] companyId={} conversationId={} notificação de mensagem criada",
                companyId, conversationId);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyDeadline(UUID companyId, UUID conversationId, UUID assigneeId, String customer, String target,
                               boolean critical) {
        if (assigneeId == null && !critical) {
            return;
        }
        String title = critical ? "Prazo vencido no atendimento" : "Prazo perto de vencer no atendimento";
        String text = customer + ": " + target.toLowerCase(java.util.Locale.ROOT)
                + (critical ? " passou do limite." : " está perto do limite.");
        String metadata = "{\"conversationId\":\"" + conversationId + "\"}";
        for (User user : userRepository.findAllByCompanyId(companyId)) {
            boolean recipient = assigneeId == null || assigneeId.equals(user.getId());
            if (!recipient || user.getStatus() == null || !user.getStatus().isActive()) {
                continue;
            }
            notificationUseCase.create(companyId,
                    new CreateNotificationRequest(user.getId(), NotificationType.MESSAGE, title, text, metadata),
                    SYSTEM_ACTOR);
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyScheduleFailed(UUID companyId, UUID conversationId, UUID userId, String reason) {
        notificationUseCase.create(companyId, new CreateNotificationRequest(userId, NotificationType.MESSAGE,
                "Mensagem programada não enviada", reason, "{\"conversationId\":\"" + conversationId + "\"}"),
                SYSTEM_ACTOR);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyAutomatedSenderIgnored(UUID companyId, UUID conversationId, String phone, String reason) {
        String title = agentName(companyId, conversationId) + ": robô detectado no WhatsApp";
        String text = formatPhone(phone) + " parece ser um atendimento automático (" + reason
                + "). O número foi colocado na lista de ignorados; remova de lá se for uma pessoa.";
        String metadata = "{\"conversationId\":\"" + conversationId + "\"}";
        for (User user : userRepository.findAllByCompanyId(companyId)) {
            if (user.getStatus() == null || !user.getStatus().isActive()) {
                continue;
            }
            notificationUseCase.create(companyId,
                    new CreateNotificationRequest(user.getId(), NotificationType.MESSAGE, title, text, metadata),
                    SYSTEM_ACTOR);
        }
        log.info("[WHATSAPP][BOT] companyId={} conversationId={} robô ignorado ({})",
                companyId, conversationId, reason);
    }

    @Override
    public void notifyHandedToTeam(UUID companyId, UUID conversationId, String phone, String reason,
                                   long pauseDays) {
        String agent = agentName(companyId, conversationId);
        String title = agent + ": conversa deixada com a equipe";
        String text = formatPhone(phone) + " não parece ser um cliente (" + reason + "). " + agent + " parou de "
                + "responder nesta conversa por " + pauseDays + " dias; responda pela caixa de entrada se precisar.";
        String metadata = "{\"conversationId\":\"" + conversationId + "\"}";
        for (User user : userRepository.findAllByCompanyId(companyId)) {
            if (user.getStatus() == null || !user.getStatus().isActive()) {
                continue;
            }
            notificationUseCase.create(companyId,
                    new CreateNotificationRequest(user.getId(), NotificationType.MESSAGE, title, text, metadata),
                    SYSTEM_ACTOR);
        }
        log.info("[WHATSAPP][HANDOFF] companyId={} conversationId={} conversa deixada com a equipe ({})",
                companyId, conversationId, reason);
    }

    private static String preview(String body) {
        if (body == null || body.isBlank()) {
            return "(sem texto)";
        }
        String oneLine = body.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= PREVIEW_MAX ? oneLine : oneLine.substring(0, PREVIEW_MAX - 1) + "…";
    }

    /** 5534991546422 → +55 (34) 99154-6422; outros formatos ficam como vieram. */
    static String formatPhone(String digits) {
        if (digits != null && digits.matches("55\\d{10,11}")) {
            String ddd = digits.substring(2, 4);
            String local = digits.substring(4);
            int split = local.length() - 4;
            return "+55 (" + ddd + ") " + local.substring(0, split) + "-" + local.substring(split);
        }
        return digits == null ? "Contato" : "+" + digits;
    }
}
