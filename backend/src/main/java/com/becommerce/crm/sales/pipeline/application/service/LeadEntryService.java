package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.analytics.audit.domain.AuditAction;
import com.becommerce.crm.analytics.audit.domain.AuditModule;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.service.ConversationContactResolver;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.sales.lead.application.dto.CreateLeadRequest;
import com.becommerce.crm.sales.lead.application.dto.UpdateLeadRequest;
import com.becommerce.crm.sales.lead.application.port.in.LeadUseCase;
import com.becommerce.crm.sales.lead.application.port.out.LeadRepository;
import com.becommerce.crm.sales.lead.domain.Lead;
import com.becommerce.crm.sales.lead.domain.LeadSource;
import com.becommerce.crm.sales.lead.domain.LeadStatus;
import com.becommerce.crm.sales.pipeline.application.dto.ConvertLeadRequest;
import com.becommerce.crm.sales.pipeline.application.dto.CreateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.dto.EntryRule;
import com.becommerce.crm.sales.pipeline.application.dto.EntryRule.Target;
import com.becommerce.crm.sales.pipeline.application.dto.EntryRuleResponse;
import com.becommerce.crm.sales.pipeline.application.dto.EntryRuleResponse.ChannelOption;
import com.becommerce.crm.sales.pipeline.application.dto.NewLeadsResponse;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.application.port.out.LeadEntryRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.LeadEntryRepository.ActiveRule;
import com.becommerce.crm.sales.pipeline.application.port.out.LeadEntryRepository.WaitingLead;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineRepository;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineConflictException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineNotFoundException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Entrada automática de quem escreve e a fila de leads que ainda não viraram oportunidade. */
@Service
public class LeadEntryService {

    private static final Logger log = LoggerFactory.getLogger(LeadEntryService.class);
    private static final int MAX_MESSAGE = 500;
    private static final int MAX_NOTES = 1000;

    private final LeadEntryRepository entries;
    private final PipelineRepository pipelines;
    private final InboxAgentRepository people;
    private final OmnichannelConversationRepository conversations;
    private final ConversationContactResolver contacts;
    private final LeadRepository leadRepository;
    private final LeadUseCase leads;
    private final OpportunityUseCase opportunities;
    private final TenantAuditRecorder auditor;

    public LeadEntryService(LeadEntryRepository entries, PipelineRepository pipelines, InboxAgentRepository people,
                            OmnichannelConversationRepository conversations, ConversationContactResolver contacts,
                            LeadRepository leadRepository, LeadUseCase leads, OpportunityUseCase opportunities,
                            TenantAuditRecorder auditor) {
        this.entries = entries;
        this.pipelines = pipelines;
        this.people = people;
        this.conversations = conversations;
        this.contacts = contacts;
        this.leadRepository = leadRepository;
        this.leads = leads;
        this.opportunities = opportunities;
        this.auditor = auditor;
    }

    @Transactional(readOnly = true)
    public EntryRuleResponse rule(UUID companyId, UUID pipelineId) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, pipelineId);
            EntryRule fallback = entries.defaultPipeline(companyId).filter(pipelineId::equals).isPresent()
                    ? EntryRule.DEFAULT : EntryRule.OFF;
            EntryRule saved = entries.find(companyId, pipelineId).orElse(fallback);
            return new EntryRuleResponse(saved,
                    entries.channels(companyId));
        });
    }

    @Transactional
    public void saveRule(UUID companyId, UUID pipelineId, EntryRule rule, UUID userId) {
        inTenant(companyId, () -> {
            requireOwned(companyId, pipelineId);
            var known = entries.channels(companyId).stream().map(ChannelOption::id).collect(Collectors.toSet());
            if (!known.containsAll(new HashSet<>(rule.channelIds()))) {
                throw new PipelineValidationException("Um dos canais escolhidos não existe mais.");
            }
            if (rule.assignedTo() != null
                    && people.findActive(companyId).stream().noneMatch(p -> p.id().equals(rule.assignedTo()))) {
                throw new PipelineValidationException("Esta pessoa não está ativa na empresa.");
            }
            // A entrada não se desliga: toda conversa vira lead, inclusive de quem já é contato.
            entries.save(companyId, pipelineId, new EntryRule(true, rule.target(), rule.channelIds(), false,
                    rule.repeatDays(), rule.defaultValue(), rule.assignedTo()));
            auditor.record(companyId, AuditAction.UPDATE, AuditModule.PIPELINE, "Pipeline", pipelineId.toString(),
                    "Entrada automática " + (rule.enabled() ? "ligada" : "desligada"), userId,
                    Map.of("target", rule.target().name()));
            return null;
        });
    }

    @Transactional(readOnly = true)
    public NewLeadsResponse newLeads(UUID companyId, UUID pipelineId, int limit) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, pipelineId);
            return entries.newLeads(companyId, pipelineId, limit);
        });
    }

    /** Cria a oportunidade na primeira etapa e tira o lead da fila. */
    @Transactional
    public OpportunityResponse convert(UUID companyId, UUID pipelineId, UUID leadId, ConvertLeadRequest request,
                                       UUID userId) {
        WaitingLead lead = inTenant(companyId, () -> {
            requireOwned(companyId, pipelineId);
            return entries.lockWaiting(companyId, leadId).orElseThrow(() -> new PipelineConflictException(
                    "Este lead já saiu da fila. Confira o quadro."));
        });
        OpportunityResponse created = opportunities.create(companyId, pipelineId, new CreateOpportunityRequest(
                request.title().trim(), request.value(), lead.contactId(), lead.assignedTo(), null,
                cut(lead.notes(), MAX_NOTES)), userId);
        setConverted(companyId, leadId);
        return created;
    }

    /**
     * Mensagem recebida. Roda fora da requisição do webhook e a cada mensagem: a repetida encontra o
     * contato já cadastrado ou o cartão já aberto e não faz nada.
     */
    @Transactional
    public void messageReceived(UUID companyId, UUID conversationId, Channel channel, String senderName,
                                String body) {
        ActiveRule active = inTenant(companyId, () -> entries.findActive(companyId, channel.getId())
                .or(() -> entries.defaultPipeline(companyId).map(id -> new ActiveRule(id, EntryRule.DEFAULT)))
                .orElse(null));
        if (active == null) {
            return;
        }
        EntryRule saved = active.rule();
        EntryRule rule = new EntryRule(true, saved.target(), saved.channelIds(), false, saved.repeatDays(),
                saved.defaultValue(), saved.assignedTo());
        boolean instagram = channel.getType() == ChannelType.INSTAGRAM;
        LocalDateTime now = LocalDateTime.now();
        record Known(UUID contactId, String phone, Lead lead) {
        }
        Known known = inTenant(companyId, () -> {
            entries.lockEntry(companyId);
            Conversation conversation = conversations.findById(conversationId).orElse(null);
            if (conversation == null || conversation.isGroup()) {
                return null;
            }
            UUID linked = contacts.find(companyId, conversation, channel.getType());
            UUID contactId = linked != null || instagram ? linked
                    : entries.findContactByPhone(companyId, conversation.getExternalPhone()).orElse(null);
            boolean skip = contactId != null
                    && (rule.onlyNew() || entries.hasOpportunity(companyId, contactId, now.minusDays(rule.repeatDays())));
            return skip ? null : new Known(contactId, instagram ? null : conversation.getExternalPhone(),
                    contactId == null ? null
                            : leadRepository.findByContactIdAndCompanyId(contactId, companyId).orElse(null));
        });
        if (known == null || known.lead() != null && rule.target() == Target.LEAD) {
            return;
        }
        String name = senderName != null && !senderName.isBlank() ? senderName.trim()
                : instagram ? "Contato do Instagram" : "Contato " + known.phone();
        UUID contactId = known.contactId() != null ? known.contactId()
                : inTenant(companyId, () -> contacts.create(companyId, name, known.phone(), channel.getType()));
        String notes = body == null || body.isBlank() ? null : "Primeira mensagem: " + cut(body.trim(), MAX_MESSAGE);
        boolean direct = rule.target() == Target.OPPORTUNITY;
        if (known.lead() == null) {
            leads.create(companyId, new CreateLeadRequest(contactId, direct ? LeadStatus.CONVERTED : LeadStatus.NEW,
                    null, null, instagram ? LeadSource.INSTAGRAM : LeadSource.WHATSAPP, null, rule.assignedTo(),
                    notes), null);
        } else if (known.lead().getStatus() != LeadStatus.CONVERTED) {
            setConverted(companyId, known.lead().getId());
        }
        if (direct) {
            opportunities.create(companyId, active.pipelineId(), new CreateOpportunityRequest(cut(name, 200),
                    rule.defaultValue(), contactId, rule.assignedTo(), null, notes), null);
        }
        inTenant(companyId, () -> {
            entries.linkContact(companyId, conversationId, contactId);
            entries.markEntry(companyId, contactId, active.pipelineId(), channel.getId());
            return null;
        });
        log.info("[FUNIL][ENTRADA] company={} conversation={} destino={}", companyId, conversationId, rule.target());
    }

    private void setConverted(UUID companyId, UUID leadId) {
        leads.update(companyId, leadId, new UpdateLeadRequest(LeadStatus.CONVERTED, null, null, null, null, null));
    }

    private void requireOwned(UUID companyId, UUID pipelineId) {
        pipelines.findById(pipelineId).filter(p -> p.getCompanyId().equals(companyId))
                .orElseThrow(() -> new PipelineNotFoundException(pipelineId));
    }

    private static String cut(String text, int max) {
        return text == null || text.length() <= max ? text : text.substring(0, max);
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
