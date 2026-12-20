package com.becommerce.crm.automation.campaign.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.automation.campaign.application.dto.AttachChannelRequest;
import com.becommerce.crm.automation.campaign.application.port.output.AudienceResolver;
import com.becommerce.crm.automation.campaign.application.port.output.CampaignEventRepository;
import com.becommerce.crm.automation.campaign.application.port.output.CampaignRepository;
import com.becommerce.crm.automation.campaign.domain.AudienceType;
import com.becommerce.crm.automation.ai.application.email.AiEmailService;
import com.becommerce.crm.automation.campaign.application.dto.ScheduleCampaignRequest;
import com.becommerce.crm.automation.campaign.domain.Campaign;
import com.becommerce.crm.automation.campaign.domain.CampaignChannel;
import com.becommerce.crm.masterdata.company.mail.CompanyMailService;
import com.becommerce.crm.automation.campaign.domain.exception.CampaignValidationException;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.template.application.port.output.TemplateRepository;
import com.becommerce.crm.communication.template.domain.MessageTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CampaignServiceAttachChannelTest {

    @Mock CampaignRepository campaignRepository;
    @Mock CampaignEventRepository eventRepository;
    @Mock AudienceResolver audienceResolver;
    @Mock CampaignExecutionService executionService;
    @Mock TenantAuditRecorder auditor;
    @Mock OmnichannelChannelRepository channelRepository;
    @Mock TemplateRepository templateRepository;
    @Mock AiEmailService aiEmail;
    @Mock CompanyMailService mail;

    private CampaignService service;
    private final UUID companyId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new CampaignService(campaignRepository, eventRepository, audienceResolver,
                executionService, auditor, channelRepository, templateRepository,
                mock(NamedParameterJdbcTemplate.class));
        service.setAiEmailService(aiEmail);
        service.setCompanyMailService(mail);
    }

    private Campaign draftCampaign() {
        Campaign campaign = Campaign.create(companyId, "Black Friday", null, AudienceType.CONTACTS, null, null, userId);
        when(campaignRepository.findById(campaign.getId())).thenReturn(Optional.of(campaign));
        return campaign;
    }

    private Channel channel(ChannelStatus status) {
        Channel channel = Channel.reconstitute(UUID.randomUUID(), companyId, ChannelType.WHATSAPP,
                ChannelProvider.EVOLUTION, "WhatsApp", status, "5534999999999", null, null,
                java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
        when(channelRepository.findById(channel.getId())).thenReturn(Optional.of(channel));
        return channel;
    }

    @Test
    void attachesActiveChannel() {
        Campaign campaign = draftCampaign();
        Channel channel = channel(ChannelStatus.ACTIVE);
        MessageTemplate template = MessageTemplate.create(companyId, "Oferta", "WHATSAPP", null, "Olá {{nome}}", null, null);
        when(templateRepository.findById(template.getId())).thenReturn(Optional.of(template));

        service.attachChannel(companyId, campaign.getId(),
                new AttachChannelRequest("WHATSAPP", channel.getId(), template.getId(), null, null), userId);

        // regressão: o canal do WhatsApp continua com provider e modelo, sem agente/objetivo
        verify(eventRepository).saveChannel(argThat(c -> !c.isEmail()
                && channel.getId().equals(c.getProviderChannelId())
                && template.getId().equals(c.getTemplateId())
                && c.getAgentProfileId() == null && c.getObjective() == null));
    }

    @Test
    void whatsappStillNeedsProviderChannelAndTemplate() {
        Campaign campaign = draftCampaign();
        assertThatThrownBy(() -> service.attachChannel(companyId, campaign.getId(),
                new AttachChannelRequest("WHATSAPP", null, UUID.randomUUID(), null, null), userId))
                .isInstanceOf(CampaignValidationException.class).hasMessageContaining("canal");
        Channel channel = channel(ChannelStatus.ACTIVE);
        assertThatThrownBy(() -> service.attachChannel(companyId, campaign.getId(),
                new AttachChannelRequest("WHATSAPP", channel.getId(), null, null, null), userId))
                .isInstanceOf(CampaignValidationException.class).hasMessageContaining("modelo");
        verify(eventRepository, never()).saveChannel(any());
    }

    private final UUID agentId = UUID.randomUUID();

    @Test
    void emailChannelNeedsAgentAndObjectiveNotTemplate() {
        Campaign campaign = draftCampaign();
        when(mail.isConfigured(companyId)).thenReturn(true);

        service.attachChannel(companyId, campaign.getId(),
                new AttachChannelRequest("EMAIL", null, null, agentId, "Kit fim de ano"), userId);

        verify(eventRepository).saveChannel(argThat(c -> c.isEmail() && agentId.equals(c.getAgentProfileId())
                && "Kit fim de ano".equals(c.getObjective()) && c.getTemplateId() == null
                && c.getProviderChannelId() == null));
        verifyNoInteractions(channelRepository, templateRepository);
    }

    @Test
    void emailChannelWithoutObjectiveIsRejected() {
        Campaign campaign = draftCampaign();
        assertThatThrownBy(() -> service.attachChannel(companyId, campaign.getId(),
                new AttachChannelRequest("EMAIL", null, null, agentId, " "), userId))
                .isInstanceOf(CampaignValidationException.class).hasMessageContaining("objetivo");
        assertThatThrownBy(() -> service.attachChannel(companyId, campaign.getId(),
                new AttachChannelRequest("EMAIL", null, null, null, "Kit"), userId))
                .isInstanceOf(CampaignValidationException.class).hasMessageContaining("agente");
    }

    @Test
    void emailChannelNeedsTheCompanyMailConfigured() {
        Campaign campaign = draftCampaign();
        when(mail.isConfigured(companyId)).thenReturn(false);
        assertThatThrownBy(() -> service.attachChannel(companyId, campaign.getId(),
                new AttachChannelRequest("EMAIL", null, null, agentId, "Kit"), userId))
                .isInstanceOf(CampaignValidationException.class)
                .hasMessage("Configure o e-mail da empresa.");
        verify(eventRepository, never()).saveChannel(any());
    }

    private CampaignChannel emailChannel(Campaign campaign, LocalDateTime previewedAt) {
        CampaignChannel ch = CampaignChannel.reconstitute(UUID.randomUUID(), companyId, campaign.getId(), "EMAIL",
                null, null, 0, LocalDateTime.now(), agentId, "Kit", previewedAt);
        when(eventRepository.findChannelByCampaignId(campaign.getId())).thenReturn(Optional.of(ch));
        return ch;
    }

    @Test
    void emailChannelAgentMustBelongToTheCompany() {
        var agentProfiles = mock(com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository.class);
        service.setAgentProfiles(agentProfiles);
        Campaign campaign = draftCampaign();
        when(agentProfiles.findById(companyId, agentId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.attachChannel(companyId, campaign.getId(),
                new AttachChannelRequest("EMAIL", null, null, agentId, "Kit"), userId))
                .isInstanceOf(CampaignValidationException.class)
                .hasMessage("Agente de e-mail não encontrado.");
        verify(eventRepository, never()).saveChannel(any());
    }

    @Test
    void emailCampaignWithDeletedAgentCannotPreviewScheduleOrRun() {
        Campaign campaign = draftCampaign();
        CampaignChannel ch = CampaignChannel.reconstitute(UUID.randomUUID(), companyId, campaign.getId(), "EMAIL",
                null, null, 0, LocalDateTime.now(), null, "Kit", LocalDateTime.now());
        when(eventRepository.findChannelByCampaignId(campaign.getId())).thenReturn(Optional.of(ch));
        org.mockito.Mockito.lenient().when(mail.isConfigured(companyId)).thenReturn(true);
        String msg = "O agente de e-mail desta campanha foi excluído.";

        assertThatThrownBy(() -> service.emailPreview(companyId, campaign.getId()))
                .isInstanceOf(CampaignValidationException.class).hasMessage(msg);
        assertThatThrownBy(() -> service.schedule(companyId, campaign.getId(),
                new ScheduleCampaignRequest(LocalDateTime.now().plusDays(1), null), userId))
                .isInstanceOf(CampaignValidationException.class).hasMessage(msg);
        assertThatThrownBy(() -> service.executeNow(companyId, campaign.getId(), userId))
                .isInstanceOf(CampaignValidationException.class).hasMessage(msg);
        verifyNoInteractions(aiEmail);
        verify(executionService, never()).startExecution(any(), any(), any());
    }

    @Test
    void emailCampaignCannotBeScheduledOrExecutedBeforeThePreview() {
        Campaign campaign = draftCampaign();
        emailChannel(campaign, null);
        when(mail.isConfigured(companyId)).thenReturn(true);

        assertThatThrownBy(() -> service.schedule(companyId, campaign.getId(),
                new ScheduleCampaignRequest(LocalDateTime.now().plusDays(1), null), userId))
                .isInstanceOf(CampaignValidationException.class).hasMessageContaining("amostras");
        assertThatThrownBy(() -> service.executeNow(companyId, campaign.getId(), userId))
                .isInstanceOf(CampaignValidationException.class).hasMessageContaining("amostras");
        verify(executionService, never()).startExecution(any(), any(), any());
    }

    @Test
    void scheduledCampaignWithChangedObjectiveCannotRunNow() {
        Campaign campaign = draftCampaign();
        campaign.transitionTo(com.becommerce.crm.automation.campaign.domain.CampaignStatus.SCHEDULED);
        emailChannel(campaign, null); // objetivo mudou: previewed_at voltou a NULL
        when(mail.isConfigured(companyId)).thenReturn(true);

        assertThatThrownBy(() -> service.executeNow(companyId, campaign.getId(), userId))
                .isInstanceOf(CampaignValidationException.class).hasMessageContaining("amostras");
        verify(executionService, never()).startExecution(any(), any(), any());
    }

    @Test
    void previewWriterFailureBecomesValidationError() {
        Campaign campaign = draftCampaign();
        emailChannel(campaign, null);
        when(audienceResolver.resolve(companyId, AudienceType.CONTACTS, null, true)).thenReturn(List.of());
        when(aiEmail.sample(companyId, agentId, "Kit", null, null))
                .thenThrow(new com.becommerce.crm.automation.ai.application.email.EmailDraftException("A IA falhou."));
        assertThatThrownBy(() -> service.emailPreview(companyId, campaign.getId()))
                .isInstanceOf(CampaignValidationException.class).hasMessage("A IA falhou.");
        verify(eventRepository, never()).markPreviewed(any());
    }

    @Test
    void previewMarksTheChannelAndReturnsUpToThreeSamples() {
        Campaign campaign = draftCampaign();
        emailChannel(campaign, null);
        List<AudienceResolver.Recipient> five = java.util.stream.IntStream.range(0, 5)
                .mapToObj(i -> new AudienceResolver.Recipient(UUID.randomUUID(), "CONTACT", null)).toList();
        when(audienceResolver.resolve(companyId, AudienceType.CONTACTS, null, true)).thenReturn(five);
        when(aiEmail.sample(eq(companyId), eq(agentId), eq("Kit"), any(), isNull()))
                .thenReturn(new AiEmailService.Sample("Ana", "Assunto", "Corpo"));

        List<AiEmailService.Sample> samples = service.emailPreview(companyId, campaign.getId());

        assertThat(samples).hasSize(3);
        verify(eventRepository).markPreviewed(campaign.getId());
    }

    @Test
    void previewWithoutAudienceUsesOneGenericSample() {
        Campaign campaign = draftCampaign();
        emailChannel(campaign, null);
        when(audienceResolver.resolve(companyId, AudienceType.CONTACTS, null, true)).thenReturn(List.of());
        when(aiEmail.sample(companyId, agentId, "Kit", null, null))
                .thenReturn(new AiEmailService.Sample("Cliente", "A", "B"));

        assertThat(service.emailPreview(companyId, campaign.getId())).hasSize(1);
    }

    @Test
    void previewRejectsNonEmailCampaign() {
        Campaign campaign = draftCampaign();
        when(eventRepository.findChannelByCampaignId(campaign.getId())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.emailPreview(companyId, campaign.getId()))
                .isInstanceOf(CampaignValidationException.class);
        verify(eventRepository, never()).markPreviewed(any());
    }

    @Test
    void responseExposesTheEmailFields() {
        Campaign campaign = draftCampaign();
        LocalDateTime when = LocalDateTime.now();
        emailChannel(campaign, when);
        var r = service.getById(companyId, campaign.getId());
        assertThat(r.channelType()).isEqualTo("EMAIL");
        assertThat(r.agentProfileId()).isEqualTo(agentId);
        assertThat(r.objective()).isEqualTo("Kit");
        assertThat(r.previewedAt()).isEqualTo(when);
    }

    @Test
    void rejectsInactiveChannel() {
        Campaign campaign = draftCampaign();
        Channel channel = channel(ChannelStatus.INACTIVE);

        assertThatThrownBy(() -> service.attachChannel(companyId, campaign.getId(),
                new AttachChannelRequest("WHATSAPP", channel.getId(), UUID.randomUUID(), null, null), userId))
                .isInstanceOf(CampaignValidationException.class)
                .hasMessageContaining("ativo");
        verify(eventRepository, never()).saveChannel(any());
    }
}
