package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolProvider;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.email.AiEmailService;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationNoteRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.sales.activity.application.dto.CreateActivityRequest;
import com.becommerce.crm.sales.activity.application.port.in.ActivityUseCase;
import com.becommerce.crm.sales.activity.domain.ActivityType;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.inTenant;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.prop;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.schema;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.text;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.truncate;

/**
 * {@code enviar_por_email}: a pessoa pede pelo WhatsApp para receber algo por e-mail (orçamento, resumo do
 * pedido) e o agente da conversa passa para o agente de e-mail da empresa, que escreve e envia na hora.
 * Fica registrado na linha do tempo do contato e como nota na conversa.
 */
@Component
public class EmailHandoffToolProvider implements AgentToolProvider {

    private static final Logger log = LoggerFactory.getLogger(EmailHandoffToolProvider.class);

    static final String SEND = "enviar_por_email";
    static final int MAX_CONTENT = 3000;

    private final AgentProfileRepository profiles;
    private final AiEmailService email;
    private final OmnichannelConversationRepository conversations;
    private final OpportunityUseCase opportunities;
    private final ActivityUseCase activities;
    private final ConversationNoteRepository notes;

    public EmailHandoffToolProvider(AgentProfileRepository profiles, AiEmailService email,
                                    OmnichannelConversationRepository conversations,
                                    OpportunityUseCase opportunities, ActivityUseCase activities,
                                    ConversationNoteRepository notes) {
        this.profiles = profiles;
        this.email = email;
        this.conversations = conversations;
        this.opportunities = opportunities;
        this.activities = activities;
        this.notes = notes;
    }

    @Override
    public String id() {
        return "email_handoff";
    }

    @Override
    public boolean isAvailable(AgentConfig agent, AgentToolSession session) {
        return session.conversationId() != null && emailAgent(session.companyId()).isPresent();
    }

    @Override
    public List<AiProvider.ToolDefinition> definitions() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("conteudo", prop("string", "Tudo o que o e-mail deve conter, com itens, quantidades, valores e "
                + "total exatamente como combinados na conversa"));
        props.put("assunto", prop("string", "Assunto sugerido, ex.: \"Seu orçamento\""));
        return List.of(new AiProvider.ToolDefinition(SEND,
                "Passa para o agente de e-mail, que envia agora para o e-mail do cadastro da pessoa.",
                schema(props, List.of("conteudo"))));
    }

    @Override
    public Optional<String> guidance(AgentConfig agent, AgentToolSession session) {
        String name = emailAgent(session.companyId()).map(p -> firstName(p.name())).orElse("agente de e-mail");
        return Optional.of("Quando a pessoa pedir algo por e-mail (orçamento, resumo do pedido), use enviar_por_email "
                + "com o conteúdo completo e os valores combinados: quem envia é " + name + ", do e-mail. Nunca diga "
                + "que não envia e-mail. Sem e-mail no cadastro, peça o e-mail, use atualizar_cadastro e depois "
                + "enviar_por_email.");
    }

    @Override
    public String execute(AgentToolSession session, AiProvider.ToolCall call) {
        Map<String, Object> args = call.arguments() == null ? Map.of() : call.arguments();
        String content = text(args.get("conteudo"));
        if (content == null) {
            return "Informe o conteúdo do e-mail (itens, valores e total).";
        }
        UUID companyId = session.companyId();
        AgentProfile agent = emailAgent(companyId).orElse(null);
        if (agent == null) {
            return "A empresa não tem agente de e-mail ligado. Diga que a equipe envia o e-mail.";
        }
        Conversation conversation = conversations.findById(session.conversationId()).orElse(null);
        UUID contactId = conversation != null && conversation.getContactId() != null
                ? conversation.getContactId() : session.contactId();
        if (contactId == null) {
            return "A pessoa ainda não tem cadastro: peça o e-mail e use atualizar_cadastro antes.";
        }
        Optional<String> blocked = inTenant(companyId, () -> email.blockedReason(companyId, contactId));
        if (blocked.isPresent()) {
            return "E-mail não enviado: " + blocked.get() + " Se faltar o e-mail, peça à pessoa e use "
                    + "atualizar_cadastro; se a empresa não tiver e-mail configurado, diga que a equipe envia.";
        }
        String name = firstName(agent.name());
        try {
            UUID dealId = openDeal(companyId, contactId);
            String subject = text(args.get("assunto"));
            String objective = "A pessoa pediu pelo WhatsApp para receber isto por e-mail. Escreva o e-mail com "
                    + "estas informações, sem mudar itens nem valores e sem inventar nada:\n"
                    + truncate(content, MAX_CONTENT)
                    + (subject == null ? "" : "\nAssunto sugerido: " + truncate(subject, 120));
            var draft = inTenant(companyId, () -> email.draft(companyId, agent.id(), objective, contactId, dealId,
                    null));
            inTenant(companyId, () -> {
                email.send(companyId, contactId, draft);
                return null;
            });
            record(companyId, session.conversationId(), contactId, dealId, name, draft.subject(), draft.body());
            log.info("[AGENT][EMAIL] {} enviou e-mail pedido na conversa (company={}, conversation={})", name,
                    companyId, session.conversationId());
            return "E-mail enviado por " + name + " (assunto: " + draft.subject() + "). Diga à pessoa que " + name
                    + ", do nosso e-mail, acabou de enviar e peça para conferir também a caixa de spam.";
        } catch (RuntimeException e) {
            log.warn("[AGENT][EMAIL] falha ao enviar (company={}, conversation={}): {}", companyId,
                    session.conversationId(), e.getMessage());
            return "Não deu para enviar o e-mail agora. Diga que a equipe envia em seguida.";
        }
    }

    /** Linha do tempo do contato e nota na conversa: a equipe vê que o e-mail saiu e por quem. */
    private void record(UUID companyId, UUID conversationId, UUID contactId, UUID dealId, String agentName,
                        String subject, String body) {
        try {
            inTenant(companyId, () -> activities.create(companyId, new CreateActivityRequest(contactId, dealId,
                    ActivityType.EMAIL, truncate(subject, 255), body + "\n\n(Enviado por " + agentName
                    + " a pedido da pessoa no WhatsApp)", LocalDateTime.now()),
                    com.becommerce.crm.automation.workflow.application.service.WorkflowActionRunner.SYSTEM_ACTOR));
        } catch (RuntimeException e) {
            log.warn("[AGENT][EMAIL] e-mail enviado sem atividade (company={}): {}", companyId, e.getMessage());
        }
        try {
            inTenant(companyId, () -> {
                notes.add(companyId, conversationId, new ConversationNoteRepository.Note(UUID.randomUUID(),
                        agentName + " enviou por e-mail: " + truncate(subject, 200), null, agentName,
                        LocalDateTime.now()));
                return null;
            });
        } catch (RuntimeException e) {
            log.warn("[AGENT][EMAIL] e-mail enviado sem nota (company={}): {}", companyId, e.getMessage());
        }
    }

    private UUID openDeal(UUID companyId, UUID contactId) {
        return inTenant(companyId, () -> opportunities.search(companyId, OpportunityStatus.OPEN, null, contactId,
                null, null, 1)).stream().findFirst().map(OpportunityResponse::id).orElse(null);
    }

    private Optional<AgentProfile> emailAgent(UUID companyId) {
        try {
            return inTenant(companyId, () -> profiles.findAll(companyId)).stream()
                    .filter(p -> p.active() && p.isEmailAgent())
                    .findFirst();
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    static String firstName(String agentName) {
        if (agentName == null || agentName.isBlank()) {
            return "agente de e-mail";
        }
        return agentName.split("[·\\-–|]")[0].strip();
    }
}
