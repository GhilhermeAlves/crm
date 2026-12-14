package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowStep;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository.Run;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository.RunStatus;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Quem responde a mensagem que chegou: o fluxo do canal ou o agente de IA.
 *
 * <ul>
 *   <li>Fluxo em andamento na conversa: a IA não responde (um só fala por vez).</li>
 *   <li>Canal com fluxo ({@code bot_flow_id}) que ainda não rodou no protocolo atual:
 *       o fluxo começa e a IA espera.</li>
 *   <li>O fluxo terminou entregando a conversa a pessoas (setor ou responsável, sem
 *       "Devolver para a IA" depois): a IA continua calada.</li>
 *   <li>Nos outros casos a IA responde, com as variáveis que o fluxo coletou.</li>
 * </ul>
 */
@Service
public class ChannelFlowOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(ChannelFlowOrchestrator.class);

    public enum Decision { AI, FLOW_RUNNING, FLOW_STARTED, HANDED_TO_PEOPLE }

    private final FlowRepository flows;
    private final ConversationFlowService flowService;

    public ChannelFlowOrchestrator(FlowRepository flows, ConversationFlowService flowService) {
        this.flows = flows;
        this.flowService = flowService;
    }

    public Decision beforeAi(UUID companyId, Conversation conversation, Channel channel) {
        if (flows.findRunning(companyId, conversation.getId()).isPresent()) {
            return Decision.FLOW_RUNNING;
        }
        Run last = flows.lastRunInCurrentTicket(companyId, conversation.getId()).orElse(null);
        if (last == null) {
            if (channel != null && channel.getBotFlowId() != null && !conversation.isGroup()) {
                try {
                    flowService.start(companyId, conversation.getId(), channel.getBotFlowId(),
                            new Actor(null, "Canal " + channel.getName()));
                    return Decision.FLOW_STARTED;
                } catch (RuntimeException e) {
                    // Fluxo apagado ou outro começou junto: a IA segue atendendo.
                    log.warn("[FLUXO][CANAL] companyId={} conversationId={} não iniciou: {}", companyId,
                            conversation.getId(), e.getMessage());
                } finally {
                    TenantContext.setCompanyId(companyId);
                }
            }
            return Decision.AI;
        }
        return last.status() == RunStatus.DONE && handedToPeople(last.steps())
                ? Decision.HANDED_TO_PEOPLE : Decision.AI;
    }

    /** Setor ou responsável sem um "Devolver para a IA" depois. */
    static boolean handedToPeople(List<FlowStep> steps) {
        boolean people = false;
        for (FlowStep step : steps) {
            switch (step.type()) {
                case QUEUE, ASSIGN -> people = true;
                case RETURN_TO_AI -> people = false;
                default -> { }
            }
        }
        return people;
    }
}
