package com.becommerce.crm.automation.workflow.application.service;

import com.becommerce.crm.automation.ai.application.email.AiEmailService;
import com.becommerce.crm.automation.ai.application.email.EmailDraft;
import com.becommerce.crm.automation.ai.application.email.EmailDraftException;
import com.becommerce.crm.automation.workflow.application.port.output.AiEmailFollowUpRepository;
import com.becommerce.crm.automation.workflow.application.port.output.AiEmailFollowUpRepository.FollowUp;
import com.becommerce.crm.automation.workflow.application.port.output.AiEmailFollowUpRepository.OpportunityState;
import com.becommerce.crm.automation.workflow.domain.TriggerEvent;
import com.becommerce.crm.automation.workflow.domain.Workflow;
import com.becommerce.crm.automation.workflow.domain.event.WorkflowTriggerEvent;
import com.becommerce.crm.sales.activity.application.port.in.ActivityUseCase;
import com.becommerce.crm.sales.activity.domain.ActivityType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiEmailFollowUpServiceTest {

    @Mock AiEmailFollowUpRepository repo;
    @Mock AiEmailService aiEmail;
    @Mock ActivityUseCase activities;

    AiEmailFollowUpService service;

    final UUID companyId = UUID.randomUUID();
    final UUID oppId = UUID.randomUUID();
    final UUID stageId = UUID.randomUUID();
    final UUID contactId = UUID.randomUUID();
    final UUID agentId = UUID.randomUUID();
    Workflow workflow;
    WorkflowTriggerEvent event;

    @BeforeEach
    void setUp() {
        service = new AiEmailFollowUpService(repo, aiEmail, activities, new ObjectMapper());
        workflow = Workflow.create(companyId, "Retomar", null, TriggerEvent.OPPORTUNITY_STALLED);
        event = WorkflowTriggerEvent.opportunityStageChanged(companyId, oppId, contactId, "Proposta",
                new BigDecimal("100"));
        lenient().when(repo.workflowActive(any(), any())).thenReturn(true);
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    private FollowUp followUp(int sends, int max, String lastSubject) {
        return new FollowUp(UUID.randomUUID(), companyId, workflow.getId(), oppId, stageId, contactId, agentId,
                "Retomar", sends, max, 72, LocalDateTime.now().minusMinutes(1), lastSubject, 0, "ATIVO", null);
    }

    private FollowUp withFailures(FollowUp f, int failures) {
        return new FollowUp(f.id(), f.companyId(), f.workflowId(), f.opportunityId(), f.stageId(), f.contactId(),
                f.agentProfileId(), f.objective(), f.sends(), f.maxSends(), f.everyHours(), f.nextAt(),
                f.lastSubject(), failures, f.status(), f.stopReason());
    }

    @Test
    void startOnlySchedulesTheFollowUpAndNeverSendsInTheTriggerThread() {
        when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "OPEN", contactId)));
        when(repo.start(any())).thenAnswer(inv -> Optional.of(inv.getArgument(0)));

        String result = service.start(workflow,
                "{\"agentProfileId\":\"" + agentId + "\",\"objective\":\"Retomar\",\"maxSends\":2,\"everyHours\":72}", event);

        assertThat(result).isEqualTo("Follow-up por e-mail agendado: o primeiro envio sai em alguns minutos.");
        verify(repo).start(argThat(f -> f.sends() == 0 && "ATIVO".equals(f.status()) && f.maxSends() == 2
                && f.everyHours() == 72 && !f.nextAt().isAfter(LocalDateTime.now())));
        verifyNoInteractions(aiEmail, activities);
        verify(repo, never()).save(any());
    }

    @Test
    void leaseIsSavedBeforeTheAiIsCalled() {
        openDealAndDraft();
        FollowUp f = followUp(0, 2, null);

        service.process(f);

        InOrder order = inOrder(repo, aiEmail);
        order.verify(repo).save(argThat(l -> l.id().equals(f.id()) && l.sends() == 0
                && l.nextAt().isAfter(LocalDateTime.now().plusMinutes(59))));
        order.verify(aiEmail).draft(any(), any(), any(), any(), any(), any());
        order.verify(aiEmail).send(any(), any(), any());
        order.verify(repo).save(argThat(l -> l.sends() == 1));
    }

    @Test
    void startSkipsWhenAFollowUpAlreadyExistsForTheStage() {
        when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "OPEN", contactId)));
        when(repo.start(any())).thenReturn(Optional.empty());

        String result = service.start(workflow,
                "{\"agentProfileId\":\"" + agentId + "\",\"objective\":\"Retomar\"}", event);

        assertThat(result).contains("Já existe");
        verify(aiEmail, never()).send(any(), any(), any());
    }

    @Test
    void secondSendTellsTheAiThePreviousSubjectAndFinishes() {
        FollowUp f = followUp(1, 2, "A1");
        when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "OPEN", contactId)));
        when(aiEmail.draft(companyId, agentId, "Retomar\n\n(Este é o envio 2 de 2.)", contactId, oppId, "A1")).thenReturn(new EmailDraft("A2", "B2"));

        FollowUp after = service.process(f);

        assertThat(after.sends()).isEqualTo(2);
        assertThat(after.status()).isEqualTo("CONCLUIDO");
        verify(repo).save(after);
    }

    @Test
    void stopsWhenTheStageChanged() {
        when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(UUID.randomUUID(), "OPEN", contactId)));
        FollowUp after = service.process(followUp(1, 2, "A1"));
        assertThat(after.status()).isEqualTo("PARADO");
        assertThat(after.stopReason()).isEqualTo("ETAPA_MUDOU");
        verify(aiEmail, never()).send(any(), any(), any());
    }

    @Test
    void stopsWhenTheDealIsClosedOrGone() {
        when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "WON", contactId)));
        assertThat(service.process(followUp(1, 2, "A1")).stopReason()).isEqualTo("NEGOCIO_FECHADO");
        when(repo.opportunity(companyId, oppId)).thenReturn(Optional.empty());
        assertThat(service.process(followUp(1, 2, "A1")).stopReason()).isEqualTo("NEGOCIO_FECHADO");
    }

    @Test
    void stopsWhenTheContactIsBlockedOrTheCompanyHasNoMail() {
        when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "OPEN", contactId)));
        when(aiEmail.blockedReason(companyId, contactId)).thenReturn(Optional.of("O contato pediu para não receber e-mails."));
        assertThat(service.process(followUp(1, 2, "A1")).stopReason()).isEqualTo("CONTATO_BLOQUEADO");
        when(aiEmail.blockedReason(companyId, contactId)).thenReturn(Optional.of("Configure o e-mail da empresa."));
        assertThat(service.process(followUp(1, 2, "A1")).stopReason()).isEqualTo("SEM_EMAIL_EMPRESA");
    }

    @Test
    void stopsWhenTheWorkflowIsOffOrTheAgentIsGone() {
        when(repo.workflowActive(companyId, workflow.getId())).thenReturn(false);
        assertThat(service.process(followUp(1, 2, "A1")).stopReason()).isEqualTo("WORKFLOW_INATIVO");
        when(repo.workflowActive(companyId, workflow.getId())).thenReturn(true);
        FollowUp noAgent = new FollowUp(UUID.randomUUID(), companyId, workflow.getId(), oppId, stageId, contactId,
                null, "Retomar", 1, 2, 72, LocalDateTime.now(), "A1", 0, "ATIVO", null);
        assertThat(service.process(noAgent).stopReason()).isEqualTo("AGENTE_EXCLUIDO");
    }

    @Test
    void aiFailureRetriesInOneHourAndStopsAfterThree() {
        when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "OPEN", contactId)));
        when(aiEmail.draft(any(), any(), any(), any(), any(), any())).thenThrow(new EmailDraftException("x"));
        FollowUp once = service.process(followUp(1, 2, "A1"));
        assertThat(once.failures()).isEqualTo(1);
        assertThat(once.nextAt()).isBefore(LocalDateTime.now().plusMinutes(61));
        FollowUp third = service.process(withFailures(followUp(1, 2, "A1"), 2));
        assertThat(third.stopReason()).isEqualTo("FALHA_IA");
    }

    private void openDealAndDraft() {
        when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "OPEN", contactId)));
        when(aiEmail.draft(any(), any(), any(), any(), any(), any())).thenReturn(new EmailDraft("A2", "B2"));
    }

    @Test
    void tenantIsReassertedAfterCollaboratorsClearItAndBeforeSaving() {
        openDealAndDraft();
        when(activities.create(any(), any(), any())).thenAnswer(inv -> {
            TenantContext.clear();
            return null;
        });
        UUID[] tenantAtSave = new UUID[1];
        org.mockito.Mockito.doAnswer(inv -> {
            tenantAtSave[0] = TenantContext.getCompanyId();
            return null;
        }).when(repo).save(any());

        service.process(followUp(1, 2, "A1"));

        assertThat(tenantAtSave[0]).isEqualTo(companyId);
    }

    @Test
    void activityFailureAfterTheSendNeverTurnsIntoARetry() {
        openDealAndDraft();
        when(activities.create(any(), any(), any())).thenThrow(new IllegalStateException("boom"));

        FollowUp after = service.process(followUp(0, 3, null));

        assertThat(after.sends()).isEqualTo(1);
        assertThat(after.failures()).isZero();
        assertThat(after.status()).isEqualTo("ATIVO");
        verify(aiEmail, org.mockito.Mockito.times(1)).send(any(), any(), any());
        verify(repo).save(argThat(f -> f.sends() == 1 && "A2".equals(f.lastSubject())));
    }
}
