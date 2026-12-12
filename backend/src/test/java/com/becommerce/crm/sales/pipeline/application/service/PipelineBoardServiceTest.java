package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.sales.pipeline.application.dto.BoardCard;
import com.becommerce.crm.sales.pipeline.application.dto.BoardFilter;
import com.becommerce.crm.sales.pipeline.application.dto.BoardSort;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineSettings;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineSettings.StageSettings;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineBoardRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineBoardRepository.Row;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineRepository;
import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;
import com.becommerce.crm.sales.pipeline.domain.Pipeline;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineConflictException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineNotFoundException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PipelineBoardServiceTest {

    private final UUID company = UUID.randomUUID();
    private final UUID pipeline = UUID.randomUUID();
    private final StageSettings first = stage(UUID.randomUUID(), "Novo");
    private final StageSettings second = stage(UUID.randomUUID(), "Proposta");
    private final PipelineBoardRepository board = mock(PipelineBoardRepository.class);
    private final PipelineRepository pipelines = mock(PipelineRepository.class);
    private final PipelineBoardService service = new PipelineBoardService(board, pipelines,
            mock(InboxAgentRepository.class), mock(TenantAuditRecorder.class));

    private static StageSettings stage(UUID id, String name) {
        return new StageSettings(id, name, null, 10, null);
    }

    private static PipelineSettings settings(StageSettings... stages) {
        return new PipelineSettings("Vendas", 7, List.of(stages));
    }

    @BeforeEach
    void data() {
        when(pipelines.findById(pipeline)).thenReturn(Optional.of(Pipeline.reconstitute(pipeline, company, "Vendas",
                null, true, LocalDateTime.now(), LocalDateTime.now())));
        when(board.settings(company, pipeline)).thenReturn(settings(first, second));
    }

    @Test
    void quadroTemTodasAsColunas_comTotaisDaColunaInteira() {
        var card = new BoardCard(UUID.randomUUID(), 12L, "Implante", BigDecimal.TEN, OpportunityStatus.OPEN,
                second.id(), null, null, null, null, null, null, null, null, true, null, null, null, null);
        when(board.find(eq(company), eq(pipeline), any(), any(), any(), anyInt())).thenReturn(
                List.of(new Row(second.id().toString(), 80, new BigDecimal("900"), 3, card)));

        var columns = service.board(company, pipeline,
                new BoardFilter(null, null, false, false, null, null, BoardSort.POSITION), 1).columns();

        assertEquals(List.of(first.id().toString(), second.id().toString(), "WON", "LOST"),
                columns.stream().map(c -> c.key()).toList());
        assertEquals(0, columns.get(0).total());
        assertEquals(80, columns.get(1).total());
        assertEquals(3, columns.get(1).stale());
        assertEquals(List.of(card), columns.get(1).cards());
    }

    @Test
    void configuracaoExigeTodasAsEtapasAtuais_eAceitaNovas() {
        var saved = settings(second, stage(null, "Visita"), first);
        service.saveSettings(company, pipeline, saved, UUID.randomUUID());
        verify(board).saveSettings(company, pipeline, saved);

        for (PipelineSettings wrong : List.of(settings(first, stage(null, "Nova")), settings(first, first),
                settings(first, second, stage(UUID.randomUUID(), "De outro funil")))) {
            assertThrows(PipelineConflictException.class,
                    () -> service.saveSettings(company, pipeline, wrong, UUID.randomUUID()));
            verify(board, never()).saveSettings(company, pipeline, wrong);
        }
        assertThrows(PipelineValidationException.class,
                () -> service.saveSettings(company, pipeline, settings(first), UUID.randomUUID()));
    }

    @Test
    void funilDeOutraEmpresaNaoExiste() {
        assertThrows(PipelineNotFoundException.class, () -> service.settings(UUID.randomUUID(), pipeline));
    }
}
