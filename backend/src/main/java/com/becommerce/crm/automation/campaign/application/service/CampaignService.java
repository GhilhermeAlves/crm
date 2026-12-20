package com.becommerce.crm.automation.campaign.application.service;

import com.becommerce.crm.automation.campaign.application.dto.CampaignMetricsResponse;
import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.automation.campaign.application.dto.CreateCampaignRequest;
import com.becommerce.crm.automation.campaign.application.dto.CampaignResponse;
import com.becommerce.crm.automation.campaign.application.dto.ScheduleCampaignRequest;
import com.becommerce.crm.automation.campaign.application.dto.UpdateCampaignRequest;
import com.becommerce.crm.automation.campaign.application.port.input.CampaignUseCase;
import com.becommerce.crm.automation.campaign.application.port.output.AudienceResolver;
import com.becommerce.crm.automation.campaign.application.port.output.CampaignEventRepository;
import com.becommerce.crm.automation.campaign.application.port.output.CampaignRepository;
import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.automation.ai.application.email.AiEmailService;
import com.becommerce.crm.automation.campaign.domain.CampaignChannel;
import com.becommerce.crm.masterdata.company.mail.CompanyMailService;
import org.springframework.beans.factory.annotation.Autowired;
import com.becommerce.crm.analytics.audit.domain.AuditAction;
import com.becommerce.crm.automation.campaign.domain.AudienceType;
import com.becommerce.crm.automation.campaign.domain.Campaign;
import com.becommerce.crm.automation.campaign.domain.CampaignStatus;
import com.becommerce.crm.automation.campaign.domain.exception.CampaignNotFoundException;
import com.becommerce.crm.automation.campaign.domain.exception.CampaignValidationException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CampaignService implements CampaignUseCase {

    private final CampaignRepository campaignRepository;
    private final CampaignEventRepository eventRepository;
    private final AudienceResolver audienceResolver;
    private final CampaignExecutionService executionService;
    private final TenantAuditRecorder auditor;
    private final com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository omnichannelChannelRepository;
    private final com.becommerce.crm.communication.template.application.port.output.TemplateRepository templateRepository;
    private final NamedParameterJdbcTemplate jdbc;
    static final String EMAIL_AGENT_DELETED = "O agente de e-mail desta campanha foi excluído.";

    // Opcionais: o e-mail depende do módulo de IA e da conta SMTP da empresa.
    private AiEmailService aiEmailService;
    private CompanyMailService companyMailService;

    public CampaignService(CampaignRepository campaignRepository,
                           CampaignEventRepository eventRepository,
                           AudienceResolver audienceResolver,
                           CampaignExecutionService executionService,
                           TenantAuditRecorder auditor,
                           com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository omnichannelChannelRepository,
                           com.becommerce.crm.communication.template.application.port.output.TemplateRepository templateRepository,
                           NamedParameterJdbcTemplate jdbc) {
        this.campaignRepository = campaignRepository;
        this.eventRepository = eventRepository;
        this.audienceResolver = audienceResolver;
        this.executionService = executionService;
        this.auditor = auditor;
        this.omnichannelChannelRepository = omnichannelChannelRepository;
        this.templateRepository = templateRepository;
        this.jdbc = jdbc;
    }

    @Autowired(required = false)
    public void setAiEmailService(AiEmailService aiEmailService) {
        this.aiEmailService = aiEmailService;
    }

    private com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository agentProfiles;

    @Autowired(required = false)
    public void setAgentProfiles(com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository agentProfiles) {
        this.agentProfiles = agentProfiles;
    }

    @Autowired(required = false)
    public void setCompanyMailService(CompanyMailService companyMailService) {
        this.companyMailService = companyMailService;
    }

    @Override
    @Transactional
    public CampaignResponse create(UUID companyId, CreateCampaignRequest request, UUID createdBy) {
        try {
            TenantContext.setCompanyId(companyId);
            AudienceType audienceType = AudienceType.valueOf(request.audienceType());
            int estimated = audienceResolver.resolve(companyId, audienceType,
                    request.audienceCriteria()).size();

            Campaign campaign = Campaign.create(companyId, request.name(), request.description(),
                    audienceType, request.audienceCriteria(), request.timezone(), createdBy);
            campaign.setEstimatedRecipients(estimated);
            Campaign saved = campaignRepository.save(campaign);

            CampaignAudit.record(auditor, companyId, AuditAction.CREATE, saved.getId(),
                    "Campanha criada: " + saved.getName(), createdBy,
                    Map.of("audienceType", saved.getAudienceType().name(),
                            "estimatedRecipients", String.valueOf(estimated)));
            return withChannel(saved);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public CampaignResponse getById(UUID companyId, UUID campaignId) {
        try {
            TenantContext.setCompanyId(companyId);
            return withChannel(requireOwned(companyId, campaignId));
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public CampaignResponse update(UUID companyId, UUID campaignId, UpdateCampaignRequest request) {
        try {
            TenantContext.setCompanyId(companyId);
            Campaign campaign = requireOwned(companyId, campaignId);
            campaign.updateDetails(request.name(), request.description());
            if (request.audienceType() != null) {
                AudienceType audienceType = AudienceType.valueOf(request.audienceType());
                campaign.updateAudience(audienceType, request.audienceCriteria());
                campaign.setEstimatedRecipients(audienceResolver.resolve(companyId, audienceType,
                        request.audienceCriteria()).size());
            }
            Campaign saved = campaignRepository.save(campaign);

            CampaignAudit.record(auditor, companyId, AuditAction.UPDATE, saved.getId(),
                    "Campanha atualizada", null, Map.of("status", saved.getStatus().name()));
            return withChannel(saved);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public void delete(UUID companyId, UUID campaignId) {
        try {
            TenantContext.setCompanyId(companyId);
            Campaign campaign = requireOwned(companyId, campaignId);
            if (campaign.getStatus() == CampaignStatus.RUNNING) {
                throw new CampaignValidationException("Campanha em execução não pode ser excluída; cancele-a primeiro.");
            }
            campaignRepository.delete(campaign);

            CampaignAudit.record(auditor, companyId, AuditAction.DELETE, campaignId,
                    "Campanha excluída", null, Map.of("name", campaign.getName()));
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CampaignResponse> list(UUID companyId, String status, String audienceType, String name, int page, int pageSize) {
        try {
            TenantContext.setCompanyId(companyId);
            var result = campaignRepository.findByCompanyWithFilters(companyId, normalizeEnum(status), normalizeEnum(audienceType), name, page, pageSize);
            List<CampaignResponse> content = result.content().stream()
                    .map(this::withChannel).toList();
            return PageResponse.of(content, page, pageSize, result.totalElements());
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public CampaignResponse attachChannel(UUID companyId, UUID campaignId,
                                          com.becommerce.crm.automation.campaign.application.dto.AttachChannelRequest request,
                                          UUID actorUserId) {
        try {
            TenantContext.setCompanyId(companyId);
            Campaign campaign = requireOwned(companyId, campaignId);
            if (campaign.getStatus() != CampaignStatus.DRAFT && campaign.getStatus() != CampaignStatus.SCHEDULED) {
                throw new CampaignValidationException("O canal só pode ser alterado em campanhas em rascunho ou agendadas.");
            }
            if ("EMAIL".equalsIgnoreCase(request.channelType())) {
                if (request.agentProfileId() == null) {
                    throw new CampaignValidationException("Escolha o agente que escreve os e-mails.");
                }
                if (agentProfiles != null && agentProfiles.findById(companyId, request.agentProfileId()).isEmpty()) {
                    throw new CampaignValidationException("Agente de e-mail não encontrado.");
                }
                if (request.objective() == null || request.objective().isBlank()) {
                    throw new CampaignValidationException("Escreva o objetivo do e-mail.");
                }
                requireMailConfigured(companyId);
                eventRepository.saveChannel(CampaignChannel.createEmail(companyId, campaignId,
                        request.agentProfileId(), request.objective()));
                CampaignAudit.record(auditor, companyId, AuditAction.UPDATE, campaignId,
                        "Canal de e-mail vinculado à campanha", actorUserId,
                        Map.of("channelType", "EMAIL", "agentProfileId", request.agentProfileId().toString()));
                return withChannel(campaign);
            }
            if (request.providerChannelId() == null) {
                throw new CampaignValidationException("Escolha o canal de envio.");
            }
            var omniChannel = omnichannelChannelRepository.findById(request.providerChannelId())
                    .orElseThrow(() -> new CampaignValidationException("Canal não encontrado."));
            if (!omniChannel.getCompanyId().equals(companyId)) {
                throw new CampaignValidationException("Canal não encontrado.");
            }
            if (omniChannel.getStatus() != com.becommerce.crm.communication.omnichannel.domain.ChannelStatus.ACTIVE) {
                throw new CampaignValidationException("O canal selecionado precisa estar ativo.");
            }
            if (request.templateId() == null) {
                throw new CampaignValidationException("Escolha o modelo da mensagem.");
            }
            com.becommerce.crm.communication.template.domain.MessageTemplate template =
                    templateRepository.findById(request.templateId())
                            .orElseThrow(() -> new com.becommerce.crm.communication.template.domain.exception.TemplateNotFoundException(
                                    request.templateId()));
            if (!template.getCompanyId().equals(companyId)) {
                throw new com.becommerce.crm.communication.template.domain.exception.TemplateNotFoundException(
                        request.templateId());
            }

            String channelType = request.channelType() != null ? request.channelType()
                    : omniChannel.getType().name();
            eventRepository.saveChannel(com.becommerce.crm.automation.campaign.domain.CampaignChannel.create(
                    companyId, campaignId, channelType, request.providerChannelId(),
                    request.templateId(), template.getVersion()));

            CampaignAudit.record(auditor, companyId, AuditAction.UPDATE, campaignId,
                    "Canal/template vinculado à campanha", actorUserId,
                    Map.of("channelType", channelType,
                            "templateId", request.templateId().toString()));
            return withChannel(campaign);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public CampaignResponse schedule(UUID companyId, UUID campaignId,
                                     ScheduleCampaignRequest request, UUID actorUserId) {
        try {
            TenantContext.setCompanyId(companyId);
            Campaign campaign = requireOwned(companyId, campaignId);
            requireChannelAttached(campaignId);
            requireEmailReady(companyId, campaignId);
            requireAudienceNotEmpty(campaign);
            if (request.scheduledAt() == null || request.scheduledAt().isBefore(LocalDateTime.now())) {
                throw new CampaignValidationException("Data de agendamento deve estar no futuro.");
            }

            if (campaign.getStatus() == CampaignStatus.DRAFT) {
                campaign.transitionTo(CampaignStatus.SCHEDULED);
            } else if (campaign.getStatus() != CampaignStatus.SCHEDULED) {
                throw new CampaignValidationException(
                        "Somente campanhas DRAFT ou SCHEDULED podem ser agendadas.");
            }
            campaign.setScheduledAt(request.scheduledAt());
            Campaign saved = campaignRepository.save(campaign);

            CampaignAudit.record(auditor, companyId, AuditAction.UPDATE, saved.getId(),
                    "Campanha agendada para " + request.scheduledAt(), actorUserId,
                    Map.of("scheduledAt", request.scheduledAt().toString()));
            return withChannel(saved);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public com.becommerce.crm.automation.campaign.application.dto.ExecutionResponse executeNow(
            UUID companyId, UUID campaignId, UUID actorUserId) {
        try {
            TenantContext.setCompanyId(companyId);
            Campaign campaign = requireOwned(companyId, campaignId);
            // O objetivo pode ter mudado com a campanha já agendada: confere em qualquer status.
            requireEmailReady(companyId, campaignId);
            if (campaign.getStatus() == CampaignStatus.DRAFT) {
                requireChannelAttached(campaignId);
                requireAudienceNotEmpty(campaign);
                campaign.transitionTo(CampaignStatus.SCHEDULED);
                campaign.setScheduledAt(LocalDateTime.now());
                campaignRepository.save(campaign);
            }
            var response = executionService.startExecution(companyId, campaignId, actorUserId);

            CampaignAudit.record(auditor, companyId, AuditAction.CUSTOM, campaignId,
                    "Execução iniciada manualmente", actorUserId, Map.of());
            return response;
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public CampaignResponse pause(UUID companyId, UUID campaignId, UUID actorUserId) {
        try {
            TenantContext.setCompanyId(companyId);
            executionService.pause(companyId, campaignId);
            Campaign campaign = requireOwned(companyId, campaignId);
            CampaignAudit.record(auditor, companyId, AuditAction.CUSTOM, campaignId, "Campanha pausada", actorUserId, Map.of());
            return withChannel(campaign);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public CampaignResponse resume(UUID companyId, UUID campaignId, UUID actorUserId) {
        try {
            TenantContext.setCompanyId(companyId);
            executionService.resume(companyId, campaignId);
            Campaign campaign = requireOwned(companyId, campaignId);
            CampaignAudit.record(auditor, companyId, AuditAction.CUSTOM, campaignId, "Campanha retomada", actorUserId, Map.of());
            return withChannel(campaign);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public CampaignResponse cancel(UUID companyId, UUID campaignId, UUID actorUserId) {
        try {
            TenantContext.setCompanyId(companyId);
            Campaign campaign = requireOwned(companyId, campaignId);
            if (campaign.getStatus() == CampaignStatus.COMPLETED
                    || campaign.getStatus() == CampaignStatus.CANCELLED) {
                throw new CampaignValidationException("Campanha já finalizada (" + campaign.getStatus() + ").");
            }
            executionService.cancel(companyId, campaignId);
            campaign.transitionTo(CampaignStatus.CANCELLED);
            Campaign saved = campaignRepository.save(campaign);
            CampaignAudit.record(auditor, companyId, AuditAction.CUSTOM, campaignId, "Campanha cancelada", actorUserId, Map.of("previousStatus", campaign.getStatus().name()));
            return withChannel(saved);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public com.becommerce.crm.automation.campaign.application.dto.ExecutionResponse getExecution(
            UUID companyId, UUID campaignId) {
        try {
            TenantContext.setCompanyId(companyId);
            requireOwned(companyId, campaignId);
            return executionService.getExecution(companyId, campaignId);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public CampaignMetricsResponse getMetrics(UUID companyId) {
        try {
            TenantContext.setCompanyId(companyId);
            MapSqlParameterSource p = new MapSqlParameterSource("companyId", companyId);
            Long campaigns = jdbc.queryForObject("SELECT COUNT(*) FROM campaigns WHERE company_id = :companyId", p, Long.class);
            Long sent = jdbc.queryForObject("SELECT COUNT(*) FROM campaign_message_events "
                    + "WHERE company_id = :companyId AND status IN ('SENT','DELIVERED','READ','RESPONDED')",
                    p, Long.class);
            Long delivered = jdbc.queryForObject("SELECT COUNT(*) FROM campaign_message_events "
                    + "WHERE company_id = :companyId AND status IN ('DELIVERED','READ','RESPONDED')",
                    p, Long.class);
            Long cost = jdbc.queryForObject("SELECT COALESCE(SUM(cost_cents),0) FROM campaigns WHERE company_id = :companyId", p, Long.class);
            long sentSafe = sent == null ? 0L : sent;
            // Sem confirmação de entrega do provedor não há taxa a mostrar.
            Double rate = sentSafe > 0 && delivered != null && delivered > 0 ? delivered * 100.0d / sentSafe : null;
            return new CampaignMetricsResponse(campaigns == null ? 0L : campaigns, sentSafe, rate, cost == null ? 0L : cost);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public List<AiEmailService.Sample> emailPreview(UUID companyId, UUID campaignId) {
        try {
            TenantContext.setCompanyId(companyId);
            Campaign campaign = requireOwned(companyId, campaignId);
            CampaignChannel ch = eventRepository.findChannelByCampaignId(campaignId)
                    .filter(CampaignChannel::isEmail)
                    .orElseThrow(() -> new CampaignValidationException("A campanha não usa o canal de e-mail."));
            if (aiEmailService == null) {
                throw new CampaignValidationException("O agente de e-mail não está disponível.");
            }
            requireAgent(ch);
            List<AudienceResolver.Recipient> recipients = audienceResolver.resolve(
                    companyId, campaign.getAudienceType(), campaign.getAudienceCriteria(), true);
            List<AiEmailService.Sample> samples;
            try {
                samples = recipients.isEmpty()
                        ? List.of(aiEmailService.sample(companyId, ch.getAgentProfileId(), ch.getObjective(), null, null))
                        : recipients.stream().limit(3).map(r -> aiEmailService.sample(companyId,
                                ch.getAgentProfileId(), ch.getObjective(), r.id(), null)).toList();
            } catch (com.becommerce.crm.automation.ai.application.email.EmailDraftException e) {
                throw new CampaignValidationException(e.getMessage());
            }
            eventRepository.markPreviewed(campaignId);
            return samples;
        } finally {
            TenantContext.clear();
        }
    }

    private void requireMailConfigured(UUID companyId) {
        if (companyMailService == null || !companyMailService.isConfigured(companyId)) {
            throw new CampaignValidationException("Configure o e-mail da empresa.");
        }
    }

    /** Campanha por e-mail só agenda/dispara com a conta da empresa configurada e as amostras vistas. */
    private void requireEmailReady(UUID companyId, UUID campaignId) {
        eventRepository.findChannelByCampaignId(campaignId).filter(CampaignChannel::isEmail).ifPresent(ch -> {
            requireAgent(ch);
            requireMailConfigured(companyId);
            if (ch.getPreviewedAt() == null) {
                throw new CampaignValidationException("Veja as amostras dos e-mails antes de agendar ou disparar.");
            }
        });
    }

    /** O agente pode ter sido excluído depois (FK com SET NULL): sem ele, nada de amostra nem envio. */
    private static void requireAgent(CampaignChannel ch) {
        if (ch.getAgentProfileId() == null) {
            throw new CampaignValidationException(EMAIL_AGENT_DELETED);
        }
    }

    private void requireChannelAttached(UUID campaignId) {
        if (eventRepository.findChannelByCampaignId(campaignId).isEmpty()) {
            throw new CampaignValidationException("Campanha precisa de canal + template antes de ser agendada/executada.");
        }
    }

    private void requireAudienceNotEmpty(Campaign campaign) {
        boolean email = eventRepository.findChannelByCampaignId(campaign.getId())
                .map(CampaignChannel::isEmail).orElse(false);
        List<AudienceResolver.Recipient> recipients = audienceResolver.resolve(
                campaign.getCompanyId(), campaign.getAudienceType(), campaign.getAudienceCriteria(), email);
        if (recipients.isEmpty()) {
            throw new CampaignValidationException(email
                    ? "Público da campanha está vazio: nenhum contato com e-mail cadastrado e que aceite receber e-mails."
                    : "Público da campanha está vazio: nenhum contato com telefone ou celular cadastrado.");
        }
        campaign.setEstimatedRecipients(recipients.size());
    }

    private Campaign requireOwned(UUID companyId, UUID campaignId) {
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new CampaignNotFoundException(campaignId));
        if (!campaign.getCompanyId().equals(companyId)) {
            throw new CampaignNotFoundException(campaignId);
        }
        return campaign;
    }

    private String normalizeEnum(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try { return CampaignStatus.valueOf(raw).name(); } catch (IllegalArgumentException ignored) {}
        try { return AudienceType.valueOf(raw).name(); } catch (IllegalArgumentException ignored) {}
        return raw;
    }

    private CampaignResponse withChannel(Campaign c) {
        var channel = eventRepository.findChannelByCampaignId(c.getId()).orElse(null);
        if (channel == null) {
            return toResponse(c);
        }
        return new CampaignResponse(c.getId(), c.getCompanyId(), c.getName(), c.getDescription(),
                c.getStatus(), c.getAudienceType(), c.getAudienceCriteria(),
                c.getEstimatedRecipients(), c.getScheduledAt(), c.getTimezone(),
                c.getStartedAt(), c.getCompletedAt(), c.getCreatedBy(), c.getCostCents(),
                channel.getId(), channel.getChannelType(), channel.getProviderChannelId(),
                channel.getTemplateId(), channel.getTemplateVersion(),
                channel.getAgentProfileId(), channel.getObjective(), channel.getPreviewedAt(),
                c.getCreatedAt(), c.getUpdatedAt());
    }

    private static CampaignResponse toResponse(Campaign c) {
        return new CampaignResponse(c.getId(), c.getCompanyId(), c.getName(), c.getDescription(),
                c.getStatus(), c.getAudienceType(), c.getAudienceCriteria(),
                c.getEstimatedRecipients(), c.getScheduledAt(), c.getTimezone(),
                c.getStartedAt(), c.getCompletedAt(), c.getCreatedBy(), c.getCostCents(),
                null, null, null, null, null, null, null, null, c.getCreatedAt(), c.getUpdatedAt());
    }
}
