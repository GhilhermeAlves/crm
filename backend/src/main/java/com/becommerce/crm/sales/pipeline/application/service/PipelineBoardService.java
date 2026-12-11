package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.analytics.audit.domain.AuditAction;
import com.becommerce.crm.analytics.audit.domain.AuditModule;
import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.sales.pipeline.application.dto.BoardFilter;
import com.becommerce.crm.sales.pipeline.application.dto.BoardResponse;
import com.becommerce.crm.sales.pipeline.application.dto.BoardResponse.Column;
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
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Quadro do funil (colunas, totais e cartões) e configuração das etapas. */
@Service
public class PipelineBoardService {

    /** Ganhas e perdidas aparecem no quadro por 30 dias; depois, só na lista de concluídas. */
    static final int CLOSED_DAYS = 30;

    private final PipelineBoardRepository board;
    private final PipelineRepository pipelines;
    private final InboxAgentRepository people;
    private final TenantAuditRecorder auditor;

    public PipelineBoardService(PipelineBoardRepository board, PipelineRepository pipelines,
                                InboxAgentRepository people, TenantAuditRecorder auditor) {
        this.board = board;
        this.pipelines = pipelines;
        this.people = people;
        this.auditor = auditor;
    }

    @Transactional(readOnly = true)
    public BoardResponse board(UUID companyId, UUID pipelineId, BoardFilter filter, int limit) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, pipelineId);
            LocalDateTime now = LocalDateTime.now();
            Map<String, List<Row>> rows = board.find(companyId, pipelineId, filter, now,
                    now.minusDays(CLOSED_DAYS), limit).stream().collect(Collectors.groupingBy(Row::column));
            List<Column> columns = new ArrayList<>();
            for (StageSettings stage : board.settings(companyId, pipelineId).stages()) {
                columns.add(column(stage.id().toString(), stage, rows));
            }
            columns.add(column(OpportunityStatus.WON.name(), null, rows));
            columns.add(column(OpportunityStatus.LOST.name(), null, rows));
            return new BoardResponse(columns);
        });
    }

    @Transactional(readOnly = true)
    public PipelineSettings settings(UUID companyId, UUID pipelineId) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, pipelineId);
            return board.settings(companyId, pipelineId);
        });
    }

    @Transactional
    public PipelineSettings saveSettings(UUID companyId, UUID pipelineId, PipelineSettings settings, UUID userId) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, pipelineId);
            int count = settings.stages().size();
            if (count < Pipeline.MIN_STAGES || count > Pipeline.MAX_STAGES) {
                throw new PipelineValidationException("O funil deve ter de " + Pipeline.MIN_STAGES + " a "
                        + Pipeline.MAX_STAGES + " etapas.");
            }
            board.lockPipeline(companyId, pipelineId);
            Set<UUID> current = board.settings(companyId, pipelineId).stages().stream().map(StageSettings::id)
                    .collect(Collectors.toSet());
            List<UUID> sent = settings.stages().stream().map(StageSettings::id).filter(Objects::nonNull).toList();
            // Etapa a mais, a menos ou repetida: a tela estava com uma versão antiga do funil.
            if (sent.size() != current.size() || !new HashSet<>(sent).equals(current)) {
                throw new PipelineConflictException("As etapas deste funil mudaram. Abra a configuração de novo.");
            }
            board.saveSettings(companyId, pipelineId, settings);
            auditor.record(companyId, AuditAction.UPDATE, AuditModule.PIPELINE, "Pipeline", pipelineId.toString(),
                    "Funil configurado: " + settings.name().trim(), userId, Map.of("stages", String.valueOf(count)));
            return board.settings(companyId, pipelineId);
        });
    }

    @Transactional(readOnly = true)
    public List<AgentOption> assignees(UUID companyId) {
        return inTenant(companyId, () -> people.findActive(companyId));
    }

    private static Column column(String key, StageSettings stage, Map<String, List<Row>> rows) {
        List<Row> cards = rows.getOrDefault(key, List.of());
        Row first = cards.isEmpty() ? new Row(key, 0, BigDecimal.ZERO, 0, null) : cards.getFirst();
        return new Column(key, stage == null ? null : stage.id(), stage == null ? null : stage.name(),
                stage == null ? null : stage.color(), stage == null ? null : stage.probability(),
                first.total(), first.value(), first.stale(), cards.stream().map(Row::card).toList());
    }

    private void requireOwned(UUID companyId, UUID pipelineId) {
        pipelines.findById(pipelineId).filter(p -> p.getCompanyId().equals(companyId))
                .orElseThrow(() -> new PipelineNotFoundException(pipelineId));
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
