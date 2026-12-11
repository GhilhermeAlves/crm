package com.becommerce.crm.sales.playbook.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.analytics.audit.domain.AuditAction;
import com.becommerce.crm.analytics.audit.domain.AuditModule;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityEventRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityEventRepository.Entry;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineBoardRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.StageRepository;
import com.becommerce.crm.sales.pipeline.domain.Opportunity;
import com.becommerce.crm.sales.pipeline.domain.OpportunityEventType;
import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;
import com.becommerce.crm.sales.pipeline.domain.Stage;
import com.becommerce.crm.sales.pipeline.domain.exception.OpportunityNotFoundException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineConflictException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineNotFoundException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import com.becommerce.crm.sales.playbook.application.dto.Playbook;
import com.becommerce.crm.sales.playbook.application.dto.PlaybookItem;
import com.becommerce.crm.sales.playbook.application.dto.SalesGuide;
import com.becommerce.crm.sales.playbook.application.dto.SalesGuide.Step;
import com.becommerce.crm.sales.playbook.application.port.out.PlaybookRepository;
import com.becommerce.crm.sales.playbook.domain.PlaybookItemKind;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Manual de vendas: edição por funil e consulta na oportunidade. */
@Service
public class PlaybookService {

    private final PlaybookRepository playbooks;
    private final PipelineRepository pipelines;
    private final StageRepository stages;
    private final OpportunityRepository opportunities;
    private final OpportunityEventRepository events;
    private final PipelineBoardRepository board;
    private final TenantAuditRecorder auditor;

    public PlaybookService(PlaybookRepository playbooks, PipelineRepository pipelines, StageRepository stages,
                           OpportunityRepository opportunities, OpportunityEventRepository events,
                           PipelineBoardRepository board, TenantAuditRecorder auditor) {
        this.playbooks = playbooks;
        this.pipelines = pipelines;
        this.stages = stages;
        this.opportunities = opportunities;
        this.events = events;
        this.board = board;
        this.auditor = auditor;
    }

    @Transactional(readOnly = true)
    public Playbook find(UUID companyId, UUID pipelineId) {
        return inTenant(companyId, () -> {
            requirePipeline(companyId, pipelineId);
            return playbooks.find(companyId, pipelineId);
        });
    }

    @Transactional
    public Playbook save(UUID companyId, UUID pipelineId, Playbook playbook, UUID userId) {
        return inTenant(companyId, () -> {
            requirePipeline(companyId, pipelineId);
            board.lockPipeline(companyId, pipelineId);
            Playbook current = playbooks.find(companyId, pipelineId);
            Set<UUID> known = current.items().stream().map(PlaybookItem::id).collect(Collectors.toSet());
            List<UUID> sent = playbook.items().stream().map(PlaybookItem::id).filter(Objects::nonNull).toList();
            if (current.version() != playbook.version() || !known.containsAll(sent)
                    || new HashSet<>(sent).size() != sent.size()) {
                throw new PipelineConflictException(
                        "Outra pessoa mudou este manual. Copie o que escreveu e abra a página de novo.");
            }
            Set<UUID> stageIds = stages.findByPipelineIdOrdered(pipelineId).stream().map(Stage::getId)
                    .collect(Collectors.toSet());
            if (playbook.items().stream().anyMatch(i -> i.stageId() != null && !stageIds.contains(i.stageId()))) {
                throw new PipelineValidationException("Uma das etapas do manual não é deste funil.");
            }
            playbooks.save(companyId, pipelineId, playbook.items().stream().map(PlaybookService::clean).toList());
            auditor.record(companyId, AuditAction.UPDATE, AuditModule.PIPELINE, "Pipeline", pipelineId.toString(),
                    "Manual de vendas alterado", userId, Map.of("items", String.valueOf(playbook.items().size())));
            return playbooks.find(companyId, pipelineId);
        });
    }

    @Transactional(readOnly = true)
    public SalesGuide guide(UUID companyId, UUID opportunityId) {
        return inTenant(companyId, () -> {
            Opportunity opportunity = requireOpportunity(companyId, opportunityId);
            UUID stageId = opportunity.getStageId();
            LocalDate today = LocalDate.now();
            List<PlaybookItem> items = playbooks.find(companyId, opportunity.getPipelineId()).items().stream()
                    .filter(i -> i.kind() != PlaybookItemKind.STEP)
                    .filter(i -> i.stageId() == null || i.stageId().equals(stageId))
                    .filter(i -> i.kind() != PlaybookItemKind.OFFER || isValidOn(i, today)).toList();
            return new SalesGuide(stages.findById(stageId).map(Stage::getName).orElse(null),
                    opportunity.getStatus() == OpportunityStatus.OPEN,
                    playbooks.steps(companyId, opportunityId, stageId), items);
        });
    }

    @Transactional
    public void check(UUID companyId, UUID opportunityId, UUID itemId, boolean done, UUID userId) {
        inTenant(companyId, () -> {
            board.lockByOpportunity(companyId, opportunityId);
            Opportunity opportunity = requireOpportunity(companyId, opportunityId);
            if (opportunity.getStatus() != OpportunityStatus.OPEN) {
                throw new PipelineValidationException("Reabra a oportunidade para mudar os passos.");
            }
            Step step = playbooks.steps(companyId, opportunityId, opportunity.getStageId()).stream()
                    .filter(s -> s.id().equals(itemId)).findFirst()
                    .orElseThrow(() -> new PipelineConflictException(
                            "Este passo não é da etapa atual. Confira a oportunidade."));
            if (step.done() != done) {
                playbooks.setDone(companyId, opportunityId, itemId, done, userId);
                events.add(companyId, opportunityId, userId, Entry.change(OpportunityEventType.STEP,
                        done ? null : step.text(), done ? step.text() : null));
            }
            return null;
        });
    }

    static boolean isValidOn(PlaybookItem offer, LocalDate day) {
        return (offer.startsOn() == null || !offer.startsOn().isAfter(day))
                && (offer.endsOn() == null || !offer.endsOn().isBefore(day));
    }

    /** Guarda só o que faz sentido para o tipo. */
    private static PlaybookItem clean(PlaybookItem item) {
        boolean offer = item.kind() == PlaybookItemKind.OFFER;
        String title = item.kind().belongsToStage() || item.title() == null || item.title().isBlank()
                ? null : item.title().trim();
        return new PlaybookItem(item.id(), item.kind(), item.stageId(), title, item.body().trim(),
                item.kind() == PlaybookItemKind.STEP && item.required(), offer ? item.startsOn() : null,
                offer ? item.endsOn() : null);
    }

    private void requirePipeline(UUID companyId, UUID pipelineId) {
        pipelines.findById(pipelineId).filter(p -> p.getCompanyId().equals(companyId))
                .orElseThrow(() -> new PipelineNotFoundException(pipelineId));
    }

    private Opportunity requireOpportunity(UUID companyId, UUID opportunityId) {
        return opportunities.findById(opportunityId).filter(o -> o.getCompanyId().equals(companyId))
                .orElseThrow(() -> new OpportunityNotFoundException(opportunityId));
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
