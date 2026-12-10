package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.MonitorArrivalResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.MonitorBoardResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.MonitorBoardResponse.AgentColumn;
import com.becommerce.crm.communication.omnichannel.application.dto.MonitorSummaryResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.PresenceState;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.MonitorRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.PresenceRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.PresenceRepository.Presence;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Painel ao vivo: indicadores, quadro por pessoa, entradas do dia e presença da equipe. */
@Service
public class MonitorService {

    /** A tela dá sinal a cada minuto; dois sinais perdidos derrubam a presença. */
    static final Duration PRESENCE_TTL = Duration.ofSeconds(150);
    static final int BOARD_LIMIT = 300;
    private static final int ARRIVALS_LIMIT = 100;

    private final MonitorRepository monitor;
    private final PresenceRepository presence;
    private final InboxAgentRepository agents;

    public MonitorService(MonitorRepository monitor, PresenceRepository presence, InboxAgentRepository agents) {
        this.monitor = monitor;
        this.presence = presence;
        this.agents = agents;
    }

    @Transactional(readOnly = true)
    public MonitorSummaryResponse summary(UUID companyId) {
        return inTenant(companyId, () -> {
            LocalDateTime now = LocalDateTime.now();
            Map<UUID, PresenceState> states = states(companyId, now);
            List<PresenceState> team = agents.findActive(companyId).stream()
                    .map(agent -> states.getOrDefault(agent.id(), PresenceState.OFFLINE)).toList();
            return monitor.summary(companyId, now).withPeople(
                    team.stream().filter(PresenceState.ONLINE::equals).count(),
                    team.stream().filter(PresenceState.PAUSED::equals).count());
        });
    }

    @Transactional(readOnly = true)
    public MonitorBoardResponse board(UUID companyId) {
        return inTenant(companyId, () -> {
            LocalDateTime now = LocalDateTime.now();
            List<ConversationResponse> found = monitor.activeConversations(companyId, now, BOARD_LIMIT + 1);
            List<ConversationResponse> shown = found.subList(0, Math.min(found.size(), BOARD_LIMIT));

            List<ConversationResponse> queue = new ArrayList<>();
            Map<UUID, List<ConversationResponse>> byAgent = new LinkedHashMap<>();
            for (ConversationResponse conversation : shown) {
                if (conversation.assigneeId() == null) {
                    queue.add(conversation);
                } else {
                    byAgent.computeIfAbsent(conversation.assigneeId(), id -> new ArrayList<>()).add(conversation);
                }
            }

            Map<UUID, PresenceState> states = states(companyId, now);
            List<AgentColumn> columns = new ArrayList<>();
            for (AgentOption agent : agents.findActive(companyId)) {
                List<ConversationResponse> own = byAgent.remove(agent.id());
                columns.add(new AgentColumn(agent.id(), agent.name(),
                        states.getOrDefault(agent.id(), PresenceState.OFFLINE), own == null ? List.of() : own));
            }
            // Conversas de quem saiu da equipe continuam visíveis, para alguém assumir.
            byAgent.forEach((userId, own) -> columns.add(new AgentColumn(userId, own.getFirst().assigneeName(),
                    PresenceState.OFFLINE, own)));
            columns.sort(Comparator.comparing(AgentColumn::presence));
            return new MonitorBoardResponse(queue, columns, found.size() > BOARD_LIMIT);
        });
    }

    @Transactional(readOnly = true)
    public List<MonitorArrivalResponse> arrivals(UUID companyId) {
        return inTenant(companyId, () -> monitor.arrivals(companyId, LocalDateTime.now(), ARRIVALS_LIMIT));
    }

    /** Sinal da tela aberta; {@code paused} nulo só renova. Devolve se a pessoa está em pausa. */
    @Transactional
    public boolean touch(UUID companyId, UUID userId, Boolean paused) {
        return inTenant(companyId, () -> presence.touch(companyId, userId, paused, LocalDateTime.now()));
    }

    /** Quem deu sinal há pouco; os demais estão desconectados. */
    @Transactional(readOnly = true)
    public Map<UUID, PresenceState> presence(UUID companyId) {
        return inTenant(companyId, () -> states(companyId, LocalDateTime.now()));
    }

    private Map<UUID, PresenceState> states(UUID companyId, LocalDateTime now) {
        return presence.findSeenAfter(companyId, now.minus(PRESENCE_TTL)).stream().collect(Collectors.toMap(
                Presence::userId, p -> p.paused() ? PresenceState.PAUSED : PresenceState.ONLINE));
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
