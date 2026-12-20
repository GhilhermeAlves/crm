package com.becommerce.crm.automation.workflow.application.service;

import com.becommerce.crm.automation.ai.application.email.AiEmailService;
import com.becommerce.crm.automation.ai.application.email.EmailBlockedException;
import com.becommerce.crm.automation.ai.application.email.EmailDraft;
import com.becommerce.crm.automation.workflow.application.port.output.AiEmailFollowUpRepository;
import com.becommerce.crm.automation.workflow.application.port.output.AiEmailFollowUpRepository.FollowUp;
import com.becommerce.crm.automation.workflow.application.port.output.AiEmailFollowUpRepository.OpportunityState;
import com.becommerce.crm.automation.workflow.domain.Workflow;
import com.becommerce.crm.automation.workflow.domain.event.WorkflowTriggerEvent;
import com.becommerce.crm.masterdata.company.mail.MailNotConfiguredException;
import com.becommerce.crm.sales.activity.application.dto.CreateActivityRequest;
import com.becommerce.crm.sales.activity.application.port.in.ActivityUseCase;
import com.becommerce.crm.sales.activity.domain.ActivityType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/** Follow-up por e-mail: primeiro envio na hora; os seguintes pelo scanner, até o limite ou uma parada. */
@Service
public class AiEmailFollowUpService {

    static final String STAGE_CHANGED = "ETAPA_MUDOU";
    static final String DEAL_CLOSED = "NEGOCIO_FECHADO";
    static final String CONTACT_BLOCKED = "CONTATO_BLOQUEADO";
    static final String NO_COMPANY_MAIL = "SEM_EMAIL_EMPRESA";
    static final String WORKFLOW_OFF = "WORKFLOW_INATIVO";
    static final String AGENT_GONE = "AGENTE_EXCLUIDO";
    static final String AI_FAILED = "FALHA_IA";
    static final int MAX_FAILURES = 3;
    private static final String NO_MAIL_REASON = "Configure o e-mail da empresa.";

    private static final Logger log = LoggerFactory.getLogger(AiEmailFollowUpService.class);

    private final AiEmailFollowUpRepository repo;
    private final AiEmailService aiEmail;
    private final ActivityUseCase activities;
    private final ObjectMapper mapper;

    public AiEmailFollowUpService(AiEmailFollowUpRepository repo, AiEmailService aiEmail,
                                  ActivityUseCase activities, ObjectMapper mapper) {
        this.repo = repo;
        this.aiEmail = aiEmail;
        this.activities = activities;
        this.mapper = mapper;
    }

    private TransactionTemplate newTransaction;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setTransactionManager(PlatformTransactionManager manager) {
        TransactionTemplate t = new TransactionTemplate(manager);
        t.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.newTransaction = t;
    }

    /** Quem chamamos (ActivityService, e-mail) pode limpar o tenant: reafirma antes de seguir. */
    private static void tenant(FollowUp f) {
        TenantContext.setCompanyId(f.companyId());
    }

    public String start(Workflow workflow, String configJson, WorkflowTriggerEvent event) {
        if (event.opportunityId() == null) {
            return "Não enviado: o gatilho não tem negócio.";
        }
        JsonNode cfg = read(configJson);
        UUID agent = uuid(cfg, "agentProfileId");
        String objective = cfg.path("objective").asText("").strip();
        if (agent == null || objective.isEmpty()) {
            return "Não enviado: ação sem agente ou objetivo.";
        }
        Optional<OpportunityState> opp = repo.opportunity(event.companyId(), event.opportunityId());
        if (opp.isEmpty() || !"OPEN".equals(opp.get().status())) {
            return "Não enviado: negócio fechado ou excluído.";
        }
        int max = clamp(cfg.path("maxSends").asInt(2), 1, 5);
        int every = clamp(cfg.path("everyHours").asInt(72), 24, 336);
        FollowUp fresh = new FollowUp(UUID.randomUUID(), event.companyId(), workflow.getId(), event.opportunityId(),
                opp.get().stageId(), opp.get().contactId(), agent, objective, 0, max, every, LocalDateTime.now(),
                null, 0, "ATIVO", null);
        return repo.start(fresh)
                .map(f -> describe(process(f)))
                .orElse("Já existe follow-up por e-mail para este negócio nesta etapa.");
    }

    /** Roda um passo e devolve o estado novo, já salvo. */
    public FollowUp process(FollowUp f) {
        tenant(f);
        FollowUp next = step(f);
        tenant(f);
        repo.save(next);
        return next;
    }

    private FollowUp step(FollowUp f) {
        if (!repo.workflowActive(f.companyId(), f.workflowId())) {
            return f.stopped(WORKFLOW_OFF);
        }
        if (f.agentProfileId() == null) {
            return f.stopped(AGENT_GONE);
        }
        Optional<OpportunityState> opp = repo.opportunity(f.companyId(), f.opportunityId());
        if (opp.isEmpty() || !"OPEN".equals(opp.get().status())) {
            return f.stopped(DEAL_CLOSED);
        }
        if (!opp.get().stageId().equals(f.stageId())) {
            return f.stopped(STAGE_CHANGED);
        }
        UUID contact = opp.get().contactId() == null ? f.contactId() : opp.get().contactId();
        Optional<String> blocked;
        try {
            blocked = contact == null ? Optional.of("Contato sem e-mail.")
                    : aiEmail.blockedReason(f.companyId(), contact);
        } finally {
            tenant(f);
        }
        if (blocked.isPresent()) {
            return f.stopped(NO_MAIL_REASON.equals(blocked.get()) ? NO_COMPANY_MAIL : CONTACT_BLOCKED);
        }
        EmailDraft draft;
        try {
            String objective = f.objective() + "\n\n(Este é o envio " + (f.sends() + 1) + " de " + f.maxSends() + ".)";
            draft = aiEmail.draft(f.companyId(), f.agentProfileId(), objective, contact,
                    f.opportunityId(), f.lastSubject());
            aiEmail.send(f.companyId(), contact, draft);
        } catch (EmailBlockedException e) {
            return f.stopped(CONTACT_BLOCKED);
        } catch (MailNotConfiguredException e) {
            return f.stopped(NO_COMPANY_MAIL);
        } catch (RuntimeException e) {
            return f.failures() + 1 >= MAX_FAILURES ? f.stopped(AI_FAILED) : f.failed(LocalDateTime.now());
        } finally {
            tenant(f);
        }
        // Ponto sem volta: o e-mail saiu. Nada abaixo pode virar nova tentativa.
        FollowUp next = f.sent(draft.subject(), LocalDateTime.now());
        logActivity(f, contact, draft);
        return next;
    }

    /** Registro na linha do tempo: transação própria e falha só vira aviso. */
    private void logActivity(FollowUp f, UUID contact, EmailDraft draft) {
        try {
            tenant(f);
            Runnable create = () -> activities.create(f.companyId(), new CreateActivityRequest(contact,
                    f.opportunityId(), ActivityType.EMAIL, draft.subject(),
                    draft.body() + "\n\n(E-mail automático do workflow)", LocalDateTime.now()),
                    WorkflowActionRunner.SYSTEM_ACTOR);
            if (newTransaction != null) {
                newTransaction.executeWithoutResult(status -> create.run());
            } else {
                create.run();
            }
        } catch (RuntimeException e) {
            log.warn("E-mail enviado, mas a atividade não foi registrada (followUp={}): {}", f.id(), e.getMessage());
        } finally {
            tenant(f);
        }
    }

    private static String describe(FollowUp f) {
        return switch (f.status()) {
            case "PARADO" -> "Follow-up por e-mail parado: " + f.stopReason();
            case "CONCLUIDO" -> "E-mail enviado (" + f.sends() + "/" + f.maxSends() + "): " + f.lastSubject();
            default -> f.sends() == 0
                    ? "E-mail não enviado agora; nova tentativa em breve."
                    : "E-mail enviado (" + f.sends() + "/" + f.maxSends() + "): " + f.lastSubject()
                            + "; próximo em " + f.everyHours() + "h se o negócio continuar parado.";
        };
    }

    private JsonNode read(String json) {
        try {
            return mapper.readTree(json == null ? "{}" : json);
        } catch (JsonProcessingException e) {
            return mapper.createObjectNode();
        }
    }

    private static UUID uuid(JsonNode cfg, String field) {
        try {
            String v = cfg.path(field).asText(null);
            return v == null || v.isBlank() ? null : UUID.fromString(v);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
