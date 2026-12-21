package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolProvider;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * {@code deixar_com_equipe}: o agente percebe que quem escreve não é um cliente
 * (outro robô, ou uma mensagem pessoal de quem trabalha na empresa: amigos, família,
 * igreja, fornecedores) e para de responder — a conversa fica com a equipe via
 * {@link AutomatedSenderGuard#handToTeam}. O número NÃO vai para a lista de
 * ignorados: isso só acontece com sinais fortes do {@link AutomatedSenderDetector}.
 * (Antes a ferramenta ignorava o número e pessoas reais sumiam do atendimento.)
 */
@Component
public class BotDetectionToolProvider implements AgentToolProvider {

    static final String HAND_TO_TEAM = "deixar_com_equipe";

    /** Resposta que o processador reconhece para não enviar nada ao robô. */
    static final String SILENCE = "__SILENCIO__";

    /** Depois que alguém da equipe devolve a conversa para a IA, ela não a repassa de volta por este tempo. */
    static final Duration RETURNED_GRACE = Duration.ofHours(24);

    private final AutomatedSenderGuard guard;
    private ConversationEventRepository eventRepository;

    public BotDetectionToolProvider(AutomatedSenderGuard guard) {
        this.guard = guard;
    }

    @Autowired(required = false)
    void setEventRepository(ConversationEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    @Override
    public String id() {
        return "bot_detection";
    }

    @Override
    public boolean isAvailable(AgentConfig agent, AgentToolSession session) {
        return session.conversationId() != null && session.phone() != null && !recentlyReturnedToAi(session);
    }

    @Override
    public List<AiProvider.ToolDefinition> definitions() {
        Map<String, Object> schema = Map.of(
                "type", "object",
                "properties", Map.of("motivo", Map.of("type", "string",
                        "description", "Por que não parece um cliente (robô ou assunto pessoal)")),
                "required", List.of("motivo"));
        return List.of(new AiProvider.ToolDefinition(HAND_TO_TEAM,
                "Para de responder nesta conversa e deixa com a equipe (robôs e mensagens pessoais que "
                        + "não são de clientes). Nada é enviado e a equipe é avisada.",
                schema));
    }

    @Override
    public Optional<String> guidance(AgentConfig agent, AgentToolSession session) {
        return Optional.of("""
                Mensagens que não são de clientes (deixar_com_equipe):
                - Este WhatsApp também recebe mensagens pessoais de quem trabalha na empresa. \
                Só chame deixar_com_equipe quando estiver claro que é assunto pessoal (amigos, família, \
                igreja, escola, lista de compras), de fornecedor, comprovante ou propaganda.
                - Faça o mesmo se for outro robô (menu de opções, "mensagem automática", assistente virtual).
                - É cliente (responda normalmente): quem manda o nome, telefone, e-mail, documento ou \
                qualquer dado solto; quem pergunta preço, produto, serviço, prazo ou horário; quem só cumprimenta.
                - Áudio, figurinha, reação ou saudação curta NÃO indicam robô: são pessoas.
                - Depois de chamar, responda exatamente __SILENCIO__ (nada será enviado).
                - Na dúvida se é um cliente, responda normalmente e pergunte como pode ajudar.""");
    }

    @Override
    public String execute(AgentToolSession session, AiProvider.ToolCall call) {
        Object reason = call.arguments() == null ? null : call.arguments().get("motivo");
        String motivo = reason == null ? "identificado pelo agente" : "agente: " + reason;
        guard.handToTeam(session.companyId(), session.conversationId(), session.phone(), motivo);
        return "Conversa deixada com a equipe. Responda exatamente " + SILENCE + " para não enviar nada.";
    }

    /**
     * A equipe devolveu esta conversa para a IA há pouco: ela já decidiu que é para responder. Sem isso a IA lia
     * o histórico pessoal antigo e repassava de novo na primeira mensagem, sem responder nada.
     */
    private boolean recentlyReturnedToAi(AgentToolSession session) {
        if (eventRepository == null) {
            return false;
        }
        try {
            return eventRepository.lastAt(session.companyId(), session.conversationId(),
                            ConversationEventType.RETURNED_TO_ASSISTANT)
                    .map(at -> at.isAfter(LocalDateTime.now().minus(RETURNED_GRACE)))
                    .orElse(false);
        } catch (RuntimeException e) {
            return false;
        } finally {
            TenantContext.setCompanyId(session.companyId());
        }
    }
}
