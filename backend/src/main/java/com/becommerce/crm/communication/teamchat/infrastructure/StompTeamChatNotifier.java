package com.becommerce.crm.communication.teamchat.infrastructure;

import com.becommerce.crm.communication.teamchat.application.port.output.TeamChatNotifier;
import com.becommerce.crm.shared.websocket.AfterCommit;
import com.becommerce.crm.shared.websocket.security.RealtimeTopics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Publica no tópico de cada participante. O aviso leva só o id: a tela busca os dados pela API. */
@Component
public class StompTeamChatNotifier implements TeamChatNotifier {

    private static final Logger log = LoggerFactory.getLogger(StompTeamChatNotifier.class);

    record Payload(UUID chatId) {
    }

    private final SimpMessagingTemplate messaging;

    public StompTeamChatNotifier(@Lazy SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @Override
    public void changed(UUID companyId, UUID chatId, Collection<UUID> userIds) {
        List<UUID> people = List.copyOf(userIds);
        AfterCommit.run(() -> people.forEach(userId -> {
            try {
                messaging.convertAndSend(RealtimeTopics.teamChat(companyId, userId), new Payload(chatId));
            } catch (RuntimeException e) {
                log.warn("Falha ao avisar o chat interno (company={}): {}", companyId, e.getMessage());
            }
        }));
    }
}
