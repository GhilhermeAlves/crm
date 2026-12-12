package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.service.ConversationContactResolver;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.sales.lead.application.port.in.LeadUseCase;
import com.becommerce.crm.sales.lead.application.port.out.LeadRepository;
import com.becommerce.crm.sales.lead.domain.Lead;
import com.becommerce.crm.sales.lead.domain.LeadSource;
import com.becommerce.crm.sales.lead.domain.LeadStatus;
import com.becommerce.crm.sales.pipeline.application.dto.ConvertLeadRequest;
import com.becommerce.crm.sales.pipeline.application.dto.EntryRule;
import com.becommerce.crm.sales.pipeline.application.dto.EntryRule.Target;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.application.port.out.LeadEntryRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.LeadEntryRepository.ActiveRule;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineRepository;
import com.becommerce.crm.sales.pipeline.domain.Pipeline;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineConflictException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LeadEntryServiceTest {

    private final UUID company = UUID.randomUUID();
    private final UUID pipeline = UUID.randomUUID();
    private final UUID contact = UUID.randomUUID();
    private final LeadEntryRepository entries = mock(LeadEntryRepository.class);
    private final PipelineRepository pipelines = mock(PipelineRepository.class);
    private final InboxAgentRepository people = mock(InboxAgentRepository.class);
    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final ConversationContactResolver contacts = mock(ConversationContactResolver.class);
    private final LeadRepository leadRepository = mock(LeadRepository.class);
    private final LeadUseCase leads = mock(LeadUseCase.class);
    private final OpportunityUseCase opportunities = mock(OpportunityUseCase.class);
    private final LeadEntryService service = new LeadEntryService(entries, pipelines, people, conversations, contacts,
            leadRepository, leads, opportunities, mock(TenantAuditRecorder.class));
    private final Channel channel = Channel.create(company, ChannelType.WHATSAPP, ChannelProvider.EVOLUTION, "Canal",
            "ext", null, null);
    private final Conversation conversation = Conversation.create(company, channel.getId(), null, "5511999998888");

    @BeforeEach
    void data() {
        when(conversations.findById(conversation.getId())).thenReturn(Optional.of(conversation));
        when(contacts.create(eq(company), any(), any(), any())).thenReturn(contact);
        Pipeline owned = mock(Pipeline.class);
        when(owned.getCompanyId()).thenReturn(company);
        when(pipelines.findById(pipeline)).thenReturn(Optional.of(owned));
    }

    private void rule(Target target, boolean onlyNew) {
        when(entries.findActive(company, channel.getId())).thenReturn(Optional.of(new ActiveRule(pipeline,
                new EntryRule(true, target, List.of(), onlyNew, 30, new BigDecimal("100"), null))));
    }

    private void receive() {
        service.messageReceived(company, conversation.getId(), channel, "Ana Lima", "Quero um orçamento");
    }

    @Test
    void semFunilAtivo_naoFazNada() {
        receive();
        verifyNoInteractions(leads, opportunities, contacts);
    }

    @Test
    void semRegraLigada_todaConversaViraLeadNoPrimeiroFunil() {
        when(entries.defaultPipeline(company)).thenReturn(Optional.of(pipeline));
        receive();
        verify(leads).create(eq(company), argThat(r -> r.contactId().equals(contact)
                && r.status() == LeadStatus.NEW), isNull());
        verify(entries).markEntry(company, contact, pipeline, channel.getId());
        verifyNoInteractions(opportunities);
    }

    @Test
    void pessoaNova_viraLeadNaFila() {
        rule(Target.LEAD, true);
        receive();
        verify(leads).create(eq(company), argThat(r -> r.contactId().equals(contact) && r.status() == LeadStatus.NEW
                && r.source() == LeadSource.WHATSAPP && r.notes().contains("Quero um orçamento")), isNull());
        verify(entries).linkContact(company, conversation.getId(), contact);
        verify(entries).markEntry(company, contact, pipeline, channel.getId());
        verifyNoInteractions(opportunities);
    }

    @Test
    void cartaoDireto_usaOValorInicial_eOLeadNaoFicaNaFila() {
        rule(Target.OPPORTUNITY, true);
        receive();
        verify(leads).create(eq(company), argThat(r -> r.status() == LeadStatus.CONVERTED), isNull());
        verify(opportunities).create(eq(company), eq(pipeline), argThat(r -> "Ana Lima".equals(r.title())
                && r.value().compareTo(new BigDecimal("100")) == 0 && r.contactId().equals(contact)), isNull());
    }

    @Test
    void pessoaJaCadastrada_comCartaoRecente_naoDuplica_mesmoComSoNovosSalvo() {
        rule(Target.OPPORTUNITY, true);
        when(contacts.find(company, conversation, ChannelType.WHATSAPP)).thenReturn(contact);
        when(entries.hasOpportunity(eq(company), eq(contact), any())).thenReturn(true);
        receive();
        verifyNoInteractions(leads, opportunities);
    }

    @Test
    void pessoaJaCadastrada_semLead_viraLead_mesmoComSoNovosSalvo() {
        rule(Target.LEAD, true);
        when(contacts.find(company, conversation, ChannelType.WHATSAPP)).thenReturn(contact);
        receive();
        verify(leads).create(eq(company), argThat(r -> r.contactId().equals(contact)), isNull());
    }

    @Test
    void leadCriadoPelaIa_naoDuplica_eViraCartaoQuandoARegraPede() {
        Lead lead = Lead.create(company, contact, LeadSource.WHATSAPP, LeadStatus.NEW, 0, null, null, null, null);
        when(contacts.find(company, conversation, ChannelType.WHATSAPP)).thenReturn(contact);
        when(leadRepository.findByContactIdAndCompanyId(contact, company)).thenReturn(Optional.of(lead));
        rule(Target.LEAD, false);
        receive();
        verifyNoInteractions(leads, opportunities);

        rule(Target.OPPORTUNITY, false);
        receive();
        verify(leads, never()).create(any(), any(), any());
        verify(leads).update(eq(company), eq(lead.getId()), argThat(r -> r.status() == LeadStatus.CONVERTED));
        verify(opportunities).create(eq(company), eq(pipeline), any(), isNull());
    }

    @Test
    void converterDuasVezes_daConflito_eRegraRecusaPessoaInativa() {
        UUID lead = UUID.randomUUID();
        when(entries.lockWaiting(company, lead)).thenReturn(Optional.empty());
        assertThrows(PipelineConflictException.class, () -> service.convert(company, pipeline, lead,
                new ConvertLeadRequest("Negócio", BigDecimal.TEN), null));
        verifyNoInteractions(opportunities);

        assertThrows(PipelineValidationException.class, () -> service.saveRule(company, pipeline,
                new EntryRule(true, Target.LEAD, List.of(), true, 30, null, UUID.randomUUID()), null));
        assertThrows(PipelineValidationException.class, () -> service.saveRule(company, pipeline,
                new EntryRule(true, Target.LEAD, List.of(UUID.randomUUID()), true, 30, null, null), null));
        verify(entries, never()).save(any(), any(), any());
    }
}
