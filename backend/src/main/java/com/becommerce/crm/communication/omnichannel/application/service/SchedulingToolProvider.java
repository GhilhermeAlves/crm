package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolProvider;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.sales.scheduling.domain.AppointmentType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Ferramentas de agenda ({@code consultar_horarios_livres}, {@code agendar_consulta})
 * no contrato comum {@link AgentToolProvider}. Disponível só quando a empresa
 * tem tipos de consulta ativos com profissional. A lógica continua em
 * {@link WhatsAppSchedulingTools}.
 */
@Component
public class SchedulingToolProvider implements AgentToolProvider {

    private final WhatsAppSchedulingTools schedulingTools;

    public SchedulingToolProvider(WhatsAppSchedulingTools schedulingTools) {
        this.schedulingTools = schedulingTools;
    }

    @Override
    public String id() {
        return "agenda";
    }

    @Override
    public boolean isAvailable(AgentConfig agent, AgentToolSession session) {
        return !schedulingTools.bookableTypes(session.companyId()).isEmpty();
    }

    @Override
    public List<AiProvider.ToolDefinition> definitions() {
        return schedulingTools.definitions();
    }

    @Override
    public Optional<String> guidance(AgentConfig agent, AgentToolSession session) {
        List<AppointmentType> types = schedulingTools.bookableTypes(session.companyId());
        return types.isEmpty() ? Optional.empty() : Optional.of(schedulingTools.guidance(types));
    }

    /** Sem tipo de consulta com profissional não há agenda: o modelo não pode citar horários. */
    static final String NO_AGENDA_GUIDANCE = "AGENDA: você NÃO tem acesso à agenda nesta conversa. "
            + "Nunca cite, sugira nem negue horários ou datas disponíveis e nunca diga que algo está marcado. "
            + "Se o paciente quiser agendar, pergunte o motivo e o dia/período de preferência e diga que "
            + "a equipe vai confirmar o horário com ele em breve.";

    @Override
    public Optional<String> unavailableGuidance(AgentConfig agent, AgentToolSession session) {
        return Optional.of(NO_AGENDA_GUIDANCE);
    }

    @Override
    public boolean readOnly(String toolName) {
        return WhatsAppSchedulingTools.CHECK_SLOTS.equals(toolName);
    }

    @Override
    public String execute(AgentToolSession session, AiProvider.ToolCall call) {
        return schedulingTools.execute(new WhatsAppSchedulingTools.Context(session.companyId(),
                session.conversationId(), session.phone(), session.senderName()), call);
    }
}
