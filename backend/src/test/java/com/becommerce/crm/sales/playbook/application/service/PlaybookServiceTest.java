package com.becommerce.crm.sales.playbook.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityEventRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineBoardRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.StageRepository;
import com.becommerce.crm.sales.pipeline.domain.Opportunity;
import com.becommerce.crm.sales.pipeline.domain.OpportunityEventType;
import com.becommerce.crm.sales.pipeline.domain.Pipeline;
import com.becommerce.crm.sales.pipeline.domain.exception.OpportunityNotFoundException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineConflictException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import com.becommerce.crm.sales.playbook.application.dto.Playbook;
import com.becommerce.crm.sales.playbook.application.dto.PlaybookItem;
import com.becommerce.crm.sales.playbook.application.dto.SalesGuide.Step;
import com.becommerce.crm.sales.playbook.application.port.out.PlaybookRepository;
import com.becommerce.crm.sales.playbook.domain.PlaybookItemKind;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlaybookServiceTest {

    private final UUID company = UUID.randomUUID();
    private final UUID pipeline = UUID.randomUUID();
    private final UUID stage = UUID.randomUUID();
    private final PlaybookRepository playbooks = mock(PlaybookRepository.class);
    private final PipelineRepository pipelines = mock(PipelineRepository.class);
    private final StageRepository stages = mock(StageRepository.class);
    private final OpportunityRepository opportunities = mock(OpportunityRepository.class);
    private final OpportunityEventRepository events = mock(OpportunityEventRepository.class);
    private final PlaybookService service = new PlaybookService(playbooks, pipelines, stages, opportunities, events,
            mock(PipelineBoardRepository.class), mock(TenantAuditRecorder.class));
    private final Opportunity deal = Opportunity.create(company, "Negócio", BigDecimal.TEN, UUID.randomUUID(),
            pipeline, stage, null, null, null);

    @BeforeEach
    void data() {
        Pipeline owned = mock(Pipeline.class);
        when(owned.getCompanyId()).thenReturn(company);
        when(pipelines.findById(pipeline)).thenReturn(Optional.of(owned));
        when(opportunities.findById(deal.getId())).thenReturn(Optional.of(deal));
    }

    private static PlaybookItem item(UUID id, PlaybookItemKind kind, UUID stage, LocalDate from, LocalDate to) {
        return new PlaybookItem(id, kind, stage, "Título", "Texto", false, from, to);
    }

    @Test
    void oferta_soValeDentroDoPeriodo_comOsDiasDasPontas() {
        LocalDate day = LocalDate.of(2026, 12, 10);
        assertTrue(PlaybookService.isValidOn(item(null, PlaybookItemKind.OFFER, null, day, day), day));
        assertTrue(PlaybookService.isValidOn(item(null, PlaybookItemKind.OFFER, null, null, null), day));
        assertFalse(PlaybookService.isValidOn(item(null, PlaybookItemKind.OFFER, null, null, day.minusDays(1)), day));
        assertFalse(PlaybookService.isValidOn(item(null, PlaybookItemKind.OFFER, null, day.plusDays(1), null), day));
    }

    @Test
    void guia_trazSoAEtapaAtual_eSemOfertaVencida() {
        var question = item(UUID.randomUUID(), PlaybookItemKind.QUESTION, stage, null, null);
        when(playbooks.find(company, pipeline)).thenReturn(new Playbook(1, List.of(question,
                item(UUID.randomUUID(), PlaybookItemKind.QUESTION, UUID.randomUUID(), null, null),
                item(UUID.randomUUID(), PlaybookItemKind.OFFER, null, null, LocalDate.now().minusDays(1)))));
        assertEquals(List.of(question), service.guide(company, deal.getId()).items());
        assertThrows(OpportunityNotFoundException.class, () -> service.guide(UUID.randomUUID(), deal.getId()));
    }

    @Test
    void salvar_recusaVersaoAntiga_eEtapaDeOutroFunil() {
        when(playbooks.find(company, pipeline)).thenReturn(new Playbook(2, List.of()));
        assertThrows(PipelineConflictException.class,
                () -> service.save(company, pipeline, new Playbook(1, List.of()), null));
        assertThrows(PipelineConflictException.class, () -> service.save(company, pipeline, new Playbook(2,
                List.of(item(UUID.randomUUID(), PlaybookItemKind.CASE, null, null, null))), null));
        assertThrows(PipelineValidationException.class, () -> service.save(company, pipeline, new Playbook(2,
                List.of(item(null, PlaybookItemKind.STEP, stage, null, null))), null));
        verify(playbooks, never()).save(any(), any(), any());
    }

    @Test
    void marcarPasso_registraUmaVez_eSoNaEtapaAtualDeOportunidadeAberta() {
        UUID step = UUID.randomUUID();
        when(playbooks.steps(company, deal.getId(), stage))
                .thenReturn(List.of(new Step(step, "Confirmar orçamento", true, false, null, null)))
                .thenReturn(List.of(new Step(step, "Confirmar orçamento", true, true, "Ana", LocalDateTime.now())));
        service.check(company, deal.getId(), step, true, null);
        service.check(company, deal.getId(), step, true, null);
        verify(playbooks, times(1)).setDone(eq(company), eq(deal.getId()), eq(step), eq(true), any());
        verify(events, times(1)).add(eq(company), eq(deal.getId()), any(), argThat(e ->
                e.type() == OpportunityEventType.STEP && "Confirmar orçamento".equals(e.to())));

        assertThrows(PipelineConflictException.class,
                () -> service.check(company, deal.getId(), UUID.randomUUID(), true, null));
        deal.markWon(LocalDateTime.now());
        assertThrows(PipelineValidationException.class,
                () -> service.check(company, deal.getId(), step, false, null));
        verify(playbooks, times(1)).setDone(any(), any(), any(), anyBoolean(), any());
    }
}
