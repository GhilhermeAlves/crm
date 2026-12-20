package com.becommerce.crm.automation.campaign.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.automation.campaign.application.port.output.AudienceResolver;
import com.becommerce.crm.automation.campaign.application.port.output.CampaignChannelDispatcher;
import com.becommerce.crm.automation.campaign.application.port.output.CampaignEventRepository;
import com.becommerce.crm.automation.campaign.application.port.output.CampaignExecutionRepository;
import com.becommerce.crm.automation.campaign.application.port.output.CampaignRepository;
import com.becommerce.crm.automation.campaign.domain.AudienceType;
import com.becommerce.crm.automation.campaign.domain.Campaign;
import com.becommerce.crm.automation.campaign.domain.CampaignChannel;
import com.becommerce.crm.automation.campaign.domain.CampaignExecution;
import com.becommerce.crm.automation.campaign.domain.CampaignMessageEvent;
import com.becommerce.crm.automation.campaign.domain.CampaignStatus;
import com.becommerce.crm.automation.campaign.infrastructure.dispatcher.EmailCampaignDispatcher;
import com.becommerce.crm.communication.template.application.port.output.TemplateRepository;
import com.becommerce.crm.identity.application.port.output.EventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CampaignExecutionServiceTest {

    private final CampaignRepository campaignRepository = mock(CampaignRepository.class);
    private final CampaignExecutionRepository executionRepository = mock(CampaignExecutionRepository.class);
    private final CampaignEventRepository eventRepository = mock(CampaignEventRepository.class);
    private final AudienceResolver audienceResolver = mock(AudienceResolver.class);
    private final TemplateRepository templateRepository = mock(TemplateRepository.class);
    private final EmailCampaignDispatcher emailDispatcher = mock(EmailCampaignDispatcher.class);
    private final CampaignChannelDispatcher whatsappDispatcher = mock(CampaignChannelDispatcher.class);

    private final UUID companyId = UUID.randomUUID();
    private final UUID agentId = UUID.randomUUID();
    private CampaignExecutionService service;

    @BeforeEach
    void setUp() {
        when(emailDispatcher.supports("EMAIL")).thenReturn(true);
        when(whatsappDispatcher.supports("WHATSAPP")).thenReturn(true);
        service = new CampaignExecutionService(campaignRepository, executionRepository, eventRepository,
                audienceResolver, templateRepository, List.of(whatsappDispatcher, emailDispatcher),
                mock(TenantAuditRecorder.class), mock(EventPublisher.class), 0L);
    }

    private CampaignChannel emailChannel(UUID campaignId) {
        return CampaignChannel.createEmail(companyId, campaignId, agentId, "Kit");
    }

    @Test
    void emailCampaignRunsWithoutTemplateAndResolvesAudienceByEmail() {
        Campaign campaign = Campaign.create(companyId, "Natal", null, AudienceType.CONTACTS, null, null, UUID.randomUUID());
        campaign.transitionTo(CampaignStatus.SCHEDULED);
        when(campaignRepository.findById(campaign.getId())).thenReturn(Optional.of(campaign));
        when(campaignRepository.claimForExecution(campaign.getId())).thenReturn(true);
        when(eventRepository.findChannelByCampaignId(campaign.getId())).thenReturn(Optional.of(emailChannel(campaign.getId())));
        when(audienceResolver.resolve(companyId, AudienceType.CONTACTS, null, true))
                .thenReturn(List.of(new AudienceResolver.Recipient(UUID.randomUUID(), "CONTACT", null)));
        when(executionRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.startExecution(companyId, campaign.getId(), UUID.randomUUID());

        verifyNoInteractions(templateRepository);
        ArgumentCaptor<CampaignExecution> saved = ArgumentCaptor.forClass(CampaignExecution.class);
        verify(executionRepository).save(saved.capture());
        assertThat(saved.getValue().getTemplateSnapshot()).isEqualTo("email:Kit");
    }

    private CampaignMessageEvent runOneEvent(CampaignChannel channel, String phone, UUID recipientId) {
        CampaignExecution execution = CampaignExecution.start(companyId, channel.getCampaignId(), "snap", 1);
        CampaignMessageEvent event = CampaignMessageEvent.createPending(companyId, execution.getId(),
                channel.getCampaignId(), recipientId, "CONTACT", phone);
        when(executionRepository.findById(execution.getId())).thenReturn(Optional.of(execution));
        when(eventRepository.findChannelByCampaignId(channel.getCampaignId())).thenReturn(Optional.of(channel));
        when(eventRepository.findPendingBatch(execution.getId(), 20)).thenReturn(List.of(event), List.of());
        service.processEvents(companyId, execution.getId());
        return event;
    }

    @Test
    void emailChannelUsesTheEmailDispatcherWithTheRecipientId() {
        CampaignChannel channel = emailChannel(UUID.randomUUID());
        UUID contactId = UUID.randomUUID();
        when(emailDispatcher.send(any(CampaignChannelDispatcher.SendCommand.class), any(), any()))
                .thenReturn(new EmailCampaignDispatcher.EmailResult("Assunto"));

        CampaignMessageEvent event = runOneEvent(channel, null, contactId);

        ArgumentCaptor<CampaignChannelDispatcher.SendCommand> cmd =
                ArgumentCaptor.forClass(CampaignChannelDispatcher.SendCommand.class);
        verify(emailDispatcher).send(cmd.capture(), org.mockito.ArgumentMatchers.eq(agentId),
                org.mockito.ArgumentMatchers.eq("Kit"));
        assertThat(cmd.getValue().recipientId()).isEqualTo(contactId);
        assertThat(cmd.getValue().providerChannelId()).isNull();
        verify(eventRepository).saveEmailSubject(event.getId(), "Assunto");
    }

    @Test
    void whatsappCampaignStillUsesTheWhatsAppDispatcher() {
        UUID providerId = UUID.randomUUID();
        CampaignChannel channel = CampaignChannel.create(companyId, UUID.randomUUID(), "WHATSAPP",
                providerId, UUID.randomUUID(), 1);
        when(whatsappDispatcher.send(any())).thenReturn(new CampaignChannelDispatcher.SendResult("ext-1"));

        CampaignMessageEvent event = runOneEvent(channel, "5534999999999", UUID.randomUUID());

        ArgumentCaptor<CampaignChannelDispatcher.SendCommand> cmd =
                ArgumentCaptor.forClass(CampaignChannelDispatcher.SendCommand.class);
        verify(whatsappDispatcher).send(cmd.capture());
        assertThat(cmd.getValue().providerChannelId()).isEqualTo(providerId);
        assertThat(cmd.getValue().to()).isEqualTo("5534999999999");
        assertThat(event.getProviderMessageId()).isEqualTo("ext-1");
        verify(eventRepository, org.mockito.Mockito.never()).saveEmailSubject(any(), any());
    }

    @Test
    void whatsappRecipientWithoutPhoneFailsWithoutDispatching() {
        CampaignChannel channel = CampaignChannel.create(companyId, UUID.randomUUID(), "WHATSAPP",
                UUID.randomUUID(), UUID.randomUUID(), 1);

        CampaignMessageEvent event = runOneEvent(channel, null, UUID.randomUUID());

        assertThat(event.getErrorReason()).contains("telefone");
        verify(whatsappDispatcher, org.mockito.Mockito.never()).send(any());
    }
}
