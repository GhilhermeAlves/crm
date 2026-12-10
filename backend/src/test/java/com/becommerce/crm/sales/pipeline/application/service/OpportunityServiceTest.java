package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.sales.pipeline.application.dto.CreateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MarkLostRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MarkWonRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MoveDirection;
import com.becommerce.crm.sales.pipeline.application.dto.MoveOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityReason;
import com.becommerce.crm.sales.pipeline.application.dto.UpdateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityDetailsRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityEventRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityReasonRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineBoardRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.StageRepository;
import com.becommerce.crm.masterdata.contact.domain.Contact;
import com.becommerce.crm.masterdata.contact.domain.exception.ContactNotFoundException;
import com.becommerce.crm.sales.pipeline.domain.Opportunity;
import com.becommerce.crm.sales.pipeline.domain.OpportunityEventType;
import com.becommerce.crm.sales.pipeline.domain.OpportunityHistory;
import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;
import com.becommerce.crm.sales.pipeline.domain.Pipeline;
import com.becommerce.crm.sales.pipeline.domain.ReasonKind;
import com.becommerce.crm.sales.pipeline.domain.Stage;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineConflictException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import com.becommerce.crm.sales.playbook.application.port.out.PlaybookRepository;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.notNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OpportunityServiceTest {

    @Mock OpportunityRepository opportunityRepository;
    @Mock PipelineRepository pipelineRepository;
    @Mock StageRepository stageRepository;
    @Mock ContactRepository contactRepository;
    @Mock PipelineBoardRepository board;
    @Mock OpportunityEventRepository events;
    @Mock OpportunityReasonRepository reasons;
    @Mock OpportunityDetailsRepository details;
    @Mock PlaybookRepository playbooks;
    @Mock TenantAuditRecorder auditor;
    @Mock com.becommerce.crm.identity.application.port.output.EventPublisher eventPublisher;

    @InjectMocks OpportunityService opportunityService;

    private final UUID companyId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        lenient().when(opportunityRepository.save(any(Opportunity.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(stageRepository.save(any(Stage.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void clearContext() {
        TenantContext.clear();
    }

    private Contact ownedContact() {
        return Contact.reconstitute(UUID.randomUUID(), companyId, "Ana", "Souza", "ana@e.com",
                null, null, null,
                null, null, null, null, null, null, null,
                LocalDateTime.now(), LocalDateTime.now(), null);
    }

    private Stage stage(UUID pipelineId, String name, int order) {
        return Stage.reconstitute(UUID.randomUUID(), pipelineId, companyId, name, null,
                order, 50, LocalDateTime.now(), LocalDateTime.now());
    }

    private Opportunity opportunity(UUID pipelineId, UUID stageId) {
        return Opportunity.reconstitute(UUID.randomUUID(), companyId, "Negócio", new BigDecimal("150.00"),
                UUID.randomUUID(), pipelineId, stageId, null, null, OpportunityStatus.OPEN,
                null, null, null, null, LocalDateTime.now(), LocalDateTime.now());
    }

    private void stubPipelineOwned(UUID pipelineId) {
        Pipeline pipeline = Pipeline.reconstitute(pipelineId, companyId, "Vendas", null, true,
                LocalDateTime.now(), LocalDateTime.now());
        when(pipelineRepository.findById(pipelineId)).thenReturn(Optional.of(pipeline));
    }

    @Test
    void shouldCreateOpportunityAtFirstStage() {
        UUID pipelineId = UUID.randomUUID();
        Contact contact = ownedContact();
        Stage s1 = stage(pipelineId, "Prospecção", 1);
        Stage s2 = stage(pipelineId, "Qualificação", 2);

        stubPipelineOwned(pipelineId);
        when(contactRepository.findById(contact.getId())).thenReturn(Optional.of(contact));
        when(stageRepository.findByPipelineIdOrdered(pipelineId)).thenReturn(List.of(s1, s2));

        var response = opportunityService.create(companyId, pipelineId,
                new CreateOpportunityRequest("Oportunidade A", new BigDecimal("150.00"), contact.getId(),
                        null, null, null), UUID.randomUUID());

        assertEquals(OpportunityStatus.OPEN, response.status());
        assertEquals(s1.getId(), response.stageId());
        assertEquals("Prospecção", response.stageName());
        verify(opportunityRepository).saveHistory(any(OpportunityHistory.class));
    }

    @Test
    void shouldRejectCreateWhenContactBelongsToAnotherCompany() {
        UUID pipelineId = UUID.randomUUID();
        Contact foreign = Contact.reconstitute(UUID.randomUUID(), UUID.randomUUID(), "Ana", "Souza",
                "ana@e.com", null, null, null,
                null, null, null, null, null, null, null,
                LocalDateTime.now(), LocalDateTime.now(), null);

        stubPipelineOwned(pipelineId);
        when(contactRepository.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThrows(ContactNotFoundException.class, () -> opportunityService.create(companyId, pipelineId,
                new CreateOpportunityRequest("X", new BigDecimal("10.00"), foreign.getId(), null, null, null),
                UUID.randomUUID()));
        verify(opportunityRepository, never()).save(any(Opportunity.class));
    }

    @Test
    void shouldAdvanceOpportunityByOneStage() {
        UUID pipelineId = UUID.randomUUID();
        Stage s1 = stage(pipelineId, "Prospecção", 1);
        Stage s2 = stage(pipelineId, "Qualificação", 2);
        Opportunity opp = opportunity(pipelineId, s1.getId());

        when(opportunityRepository.findById(opp.getId())).thenReturn(Optional.of(opp));
        when(stageRepository.findByPipelineIdOrdered(pipelineId)).thenReturn(List.of(s1, s2));

        var response = opportunityService.move(companyId, opp.getId(),
                new MoveOpportunityRequest(MoveDirection.ADVANCE, null), UUID.randomUUID());

        assertEquals(s2.getId(), response.stageId());
        assertEquals("Qualificação", response.stageName());
        verify(opportunityRepository).saveHistory(any(OpportunityHistory.class));
    }

    @Test
    void shouldRejectRegressOnFirstStage() {
        UUID pipelineId = UUID.randomUUID();
        Stage s1 = stage(pipelineId, "Prospecção", 1);
        Stage s2 = stage(pipelineId, "Qualificação", 2);
        Opportunity opp = opportunity(pipelineId, s1.getId());

        when(opportunityRepository.findById(opp.getId())).thenReturn(Optional.of(opp));
        when(stageRepository.findByPipelineIdOrdered(pipelineId)).thenReturn(List.of(s1, s2));

        assertThrows(PipelineValidationException.class, () -> opportunityService.move(companyId, opp.getId(),
                new MoveOpportunityRequest(MoveDirection.REGRESS, null), UUID.randomUUID()));
        verify(opportunityRepository, never()).save(any(Opportunity.class));
    }

    @Test
    void shouldRejectAdvanceWhenAtLastStage() {
        UUID pipelineId = UUID.randomUUID();
        Stage s1 = stage(pipelineId, "Prospecção", 1);
        Stage s2 = stage(pipelineId, "Qualificação", 2);
        Opportunity opp = opportunity(pipelineId, s2.getId());

        when(opportunityRepository.findById(opp.getId())).thenReturn(Optional.of(opp));
        when(stageRepository.findByPipelineIdOrdered(pipelineId)).thenReturn(List.of(s1, s2));

        assertThrows(PipelineValidationException.class, () -> opportunityService.move(companyId, opp.getId(),
                new MoveOpportunityRequest(MoveDirection.ADVANCE, null), UUID.randomUUID()));
    }

    @Test
    void shouldRejectWinWhenNotAtLastStage() {
        UUID pipelineId = UUID.randomUUID();
        Stage s1 = stage(pipelineId, "Prospecção", 1);
        Stage s2 = stage(pipelineId, "Qualificação", 2);
        Opportunity opp = opportunity(pipelineId, s1.getId());

        when(opportunityRepository.findById(opp.getId())).thenReturn(Optional.of(opp));
        when(stageRepository.findByPipelineIdOrdered(pipelineId)).thenReturn(List.of(s1, s2));

        assertThrows(PipelineValidationException.class,
                () -> opportunityService.markWon(companyId, opp.getId(), null, UUID.randomUUID()));
    }

    @Test
    void shouldRejectLostWithoutReason() {
        UUID pipelineId = UUID.randomUUID();
        Opportunity opp = opportunity(pipelineId, UUID.randomUUID());

        assertThrows(PipelineValidationException.class, () -> opportunityService.markLost(companyId, opp.getId(),
                new MarkLostRequest(" "), UUID.randomUUID()));
        verify(opportunityRepository, never()).save(any(Opportunity.class));
    }

    @Test
    void shouldMarkLostAtAnyStage() {
        UUID pipelineId = UUID.randomUUID();
        Stage s1 = stage(pipelineId, "Novo", 1);
        Opportunity opp = opportunity(pipelineId, s1.getId());

        when(opportunityRepository.findById(opp.getId())).thenReturn(Optional.of(opp));
        when(stageRepository.findById(s1.getId())).thenReturn(Optional.of(s1));

        var response = opportunityService.markLost(companyId, opp.getId(),
                new MarkLostRequest("Preço alto"), UUID.randomUUID());

        assertEquals(OpportunityStatus.LOST, response.status());
        assertEquals("Preço alto", response.lossReason());
        verify(opportunityRepository).save(any(Opportunity.class));
    }

    @Test
    void shouldRejectWinTwice() {
        UUID pipelineId = UUID.randomUUID();
        Stage s1 = stage(pipelineId, "Novo", 1);
        Opportunity opp = opportunity(pipelineId, s1.getId());
        opp.markWon(java.time.LocalDateTime.now());

        when(opportunityRepository.findById(opp.getId())).thenReturn(Optional.of(opp));
        when(stageRepository.findByPipelineIdOrdered(pipelineId)).thenReturn(List.of(s1));
        when(stageRepository.findById(s1.getId())).thenReturn(Optional.of(s1));

        PipelineValidationException ex = assertThrows(PipelineValidationException.class,
                () -> opportunityService.markWon(companyId, opp.getId(), null, UUID.randomUUID()));
        assertEquals("Esta oportunidade já foi concluída como ganha.", ex.getMessage());
        verify(opportunityRepository, never()).save(any(Opportunity.class));
    }

    private MoveOpportunityRequest to(UUID stageId, UUID fromStageId, UUID afterId) {
        return new MoveOpportunityRequest(null, null, stageId, fromStageId, afterId);
    }

    @Test
    void moveDiretoParaOutraEtapa_naPosicaoPedida_eRegistraUmaVez() {
        UUID pipelineId = UUID.randomUUID();
        List<Stage> stages = List.of(stage(pipelineId, "Novo", 1), stage(pipelineId, "Proposta", 2),
                stage(pipelineId, "Fechamento", 3));
        Opportunity opportunity = opportunity(pipelineId, stages.get(0).getId());
        UUID above = UUID.randomUUID();
        when(opportunityRepository.findById(opportunity.getId())).thenReturn(Optional.of(opportunity));
        when(stageRepository.findByPipelineIdOrdered(pipelineId)).thenReturn(stages);

        var moved = opportunityService.move(companyId, opportunity.getId(),
                to(stages.get(2).getId(), stages.get(0).getId(), above), UUID.randomUUID());

        assertEquals(stages.get(2).getId(), moved.stageId());
        verify(board).place(eq(companyId), eq(opportunity.getId()), eq(stages.get(2).getId()), eq(above), notNull());
        verify(opportunityRepository, times(1)).saveHistory(any());
        // O funil é travado antes de ler a oportunidade.
        var order = inOrder(board, opportunityRepository);
        order.verify(board).lockByOpportunity(companyId, opportunity.getId());
        order.verify(opportunityRepository).findById(opportunity.getId());
    }

    @Test
    void trocarDeLugarNaColuna_naoContaComoMovimentacao() {
        UUID pipelineId = UUID.randomUUID();
        List<Stage> stages = List.of(stage(pipelineId, "Novo", 1), stage(pipelineId, "Proposta", 2));
        Opportunity opportunity = opportunity(pipelineId, stages.get(0).getId());
        UUID above = UUID.randomUUID();
        when(opportunityRepository.findById(opportunity.getId())).thenReturn(Optional.of(opportunity));
        when(stageRepository.findByPipelineIdOrdered(pipelineId)).thenReturn(stages);

        opportunityService.move(companyId, opportunity.getId(), to(stages.get(0).getId(), null, above),
                UUID.randomUUID());

        verify(board).place(companyId, opportunity.getId(), stages.get(0).getId(), above, null);
        verify(opportunityRepository, never()).saveHistory(any());
        verifyNoInteractions(eventPublisher, auditor);
    }

    @Test
    void naoMoveSeOutraPessoaMoveuAntes_nemParaEtapaDeOutroFunil() {
        UUID pipelineId = UUID.randomUUID();
        List<Stage> stages = List.of(stage(pipelineId, "Novo", 1), stage(pipelineId, "Proposta", 2));
        Opportunity opportunity = opportunity(pipelineId, stages.get(1).getId());
        when(opportunityRepository.findById(opportunity.getId())).thenReturn(Optional.of(opportunity));
        lenient().when(stageRepository.findByPipelineIdOrdered(pipelineId)).thenReturn(stages);
        UUID id = opportunity.getId();

        assertThrows(PipelineConflictException.class, () -> opportunityService.move(companyId, id,
                to(stages.get(1).getId(), stages.get(0).getId(), null), UUID.randomUUID()));
        assertThrows(PipelineValidationException.class, () -> opportunityService.move(companyId, id,
                to(UUID.randomUUID(), null, null), UUID.randomUUID()));
        verify(opportunityRepository, never()).save(any());
        verify(board, never()).place(any(), any(), any(), any(), any());
    }

    private Opportunity found(UUID pipelineId, Stage stage) {
        Opportunity opportunity = opportunity(pipelineId, stage.getId());
        when(opportunityRepository.findById(opportunity.getId())).thenReturn(Optional.of(opportunity));
        lenient().when(stageRepository.findById(stage.getId())).thenReturn(Optional.of(stage));
        lenient().when(stageRepository.findByPipelineIdOrdered(pipelineId)).thenReturn(List.of(stage));
        return opportunity;
    }

    @Test
    void perderComMotivoDaLista_juntaOTextoLivre_eExigeMotivoAtivo() {
        UUID pipelineId = UUID.randomUUID();
        Opportunity opp = found(pipelineId, stage(pipelineId, "Novo", 1));
        var price = new OpportunityReason(UUID.randomUUID(), "Preço");
        lenient().when(reasons.findActive(companyId, ReasonKind.LOST, price.id())).thenReturn(Optional.of(price));

        assertThrows(PipelineValidationException.class, () -> opportunityService.markLost(companyId, opp.getId(),
                new MarkLostRequest(null, UUID.randomUUID()), UUID.randomUUID()));
        verify(opportunityRepository, never()).save(any());

        var lost = opportunityService.markLost(companyId, opp.getId(),
                new MarkLostRequest(" achou caro ", price.id()), UUID.randomUUID());
        assertEquals("Preço: achou caro", lost.lossReason());
        verify(events).setReason(companyId, opp.getId(), price);
        verify(events).add(eq(companyId), eq(opp.getId()), any(),
                argThat(e -> e.type() == OpportunityEventType.LOST && "Preço: achou caro".equals(e.note())));
    }

    @Test
    void ganharAceitaMotivo_eReabrirVoltaParaAEtapaSemMotivo() {
        UUID pipelineId = UUID.randomUUID();
        Stage last = stage(pipelineId, "Fechamento", 1);
        Opportunity opp = found(pipelineId, last);
        var trust = new OpportunityReason(UUID.randomUUID(), "Confiança");
        when(reasons.findActive(companyId, ReasonKind.WON, trust.id())).thenReturn(Optional.of(trust));
        UUID id = opp.getId();
        assertThrows(PipelineValidationException.class,
                () -> opportunityService.reopen(companyId, id, UUID.randomUUID()));

        assertEquals(OpportunityStatus.WON, opportunityService.markWon(companyId, id,
                new MarkWonRequest(trust.id(), null), UUID.randomUUID()).status());
        verify(events).setReason(companyId, id, trust);

        var reopened = opportunityService.reopen(companyId, id, UUID.randomUUID());
        assertEquals(OpportunityStatus.OPEN, reopened.status());
        assertNull(reopened.wonAt());
        verify(events).setReason(companyId, id, null);
        verify(board).place(eq(companyId), eq(id), eq(last.getId()), isNull(), notNull());
        verify(events).add(eq(companyId), eq(id), any(), argThat(e -> e.type() == OpportunityEventType.REOPENED));
    }

    @Test
    void alterarRegistraSoOQueMudou() {
        UUID pipelineId = UUID.randomUUID();
        Opportunity opp = found(pipelineId, stage(pipelineId, "Novo", 1));
        UUID ana = UUID.randomUUID();
        lenient().when(events.personName(ana)).thenReturn("Ana");

        opportunityService.update(companyId, opp.getId(), new UpdateOpportunityRequest("Negócio",
                new BigDecimal("150"), ana, null, null), UUID.randomUUID());
        verify(events, times(1)).add(any(), any(), any(), any());
        verify(events).add(eq(companyId), eq(opp.getId()), any(), argThat(e ->
                e.type() == OpportunityEventType.ASSIGNEE && e.from() == null && "Ana".equals(e.to())));

        opportunityService.update(companyId, opp.getId(), new UpdateOpportunityRequest("Negócio",
                new BigDecimal("200"), ana, null, null), UUID.randomUUID());
        verify(events).add(eq(companyId), eq(opp.getId()), any(), argThat(e ->
                e.type() == OpportunityEventType.VALUE && "150.00".equals(e.from()) && "200.00".equals(e.to())));
    }

    @Test
    void passoObrigatorioPendente_impedeAvancarEGanhar_masNaoVoltarNemPerder() {
        UUID pipelineId = UUID.randomUUID();
        Stage first = stage(pipelineId, "Novo", 1);
        Stage second = stage(pipelineId, "Proposta", 2);
        Stage third = stage(pipelineId, "Fechamento", 3);
        Opportunity opp = opportunity(pipelineId, first.getId());
        when(opportunityRepository.findById(opp.getId())).thenReturn(Optional.of(opp));
        when(stageRepository.findByPipelineIdOrdered(pipelineId)).thenReturn(List.of(first, second, third));
        lenient().when(stageRepository.findById(third.getId())).thenReturn(Optional.of(third));
        lenient().when(playbooks.pendingSteps(any(), any(), any())).thenReturn(List.of("Confirmar orçamento"));
        UUID user = UUID.randomUUID();
        UUID id = opp.getId();

        var error = assertThrows(PipelineValidationException.class, () -> opportunityService.move(companyId, id,
                new MoveOpportunityRequest(null, null, third.getId(), null, null), user));
        assertEquals("Falta cumprir antes de avançar: Confirmar orçamento.", error.getMessage());
        assertEquals(first.getId(), opp.getStageId());
        // Pular etapas cobra também os passos das que ficaram no meio.
        verify(playbooks).pendingSteps(companyId, id, List.of(first.getId(), second.getId()));

        opp.moveTo(third.getId());
        assertThrows(PipelineValidationException.class, () -> opportunityService.markWon(companyId, id, null, user));
        assertEquals(second.getId(), opportunityService.move(companyId, id,
                new MoveOpportunityRequest(null, null, second.getId(), null, null), user).stageId());
        lenient().when(stageRepository.findById(second.getId())).thenReturn(Optional.of(second));
        assertEquals(OpportunityStatus.LOST, opportunityService.markLost(companyId, id,
                new MarkLostRequest("Desistiu"), user).status());
    }
}
