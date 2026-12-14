package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.identity.application.port.output.EventPublisher;
import com.becommerce.crm.sales.pipeline.application.dto.CreateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MarkLostRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MarkWonRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MoveDirection;
import com.becommerce.crm.sales.pipeline.application.dto.MoveOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityEvent;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityHistoryResponse;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityReason;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse;
import com.becommerce.crm.sales.pipeline.application.dto.UpdateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityDetailsRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityEventRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityEventRepository.Entry;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityReasonRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineBoardRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.StageRepository;
import com.becommerce.crm.analytics.audit.domain.AuditAction;
import com.becommerce.crm.analytics.audit.domain.AuditModule;
import com.becommerce.crm.masterdata.contact.domain.Contact;
import com.becommerce.crm.masterdata.contact.domain.exception.ContactNotFoundException;
import com.becommerce.crm.sales.pipeline.domain.Opportunity;
import com.becommerce.crm.sales.pipeline.domain.OpportunityEventType;
import com.becommerce.crm.sales.pipeline.domain.OpportunityHistory;
import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;
import com.becommerce.crm.sales.pipeline.domain.Pipeline;
import com.becommerce.crm.sales.pipeline.domain.ReasonKind;
import com.becommerce.crm.sales.pipeline.domain.Stage;
import com.becommerce.crm.sales.pipeline.domain.exception.OpportunityNotFoundException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineConflictException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineNotFoundException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import com.becommerce.crm.sales.pipeline.domain.exception.StageNotFoundException;
import com.becommerce.crm.automation.workflow.domain.event.WorkflowTriggerEvent;
import com.becommerce.crm.sales.playbook.application.port.out.PlaybookRepository;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Oportunidades (Sprint 11). Regras: contato da própria empresa e ativo
 * (P-010/P-011); movimento de ±1 estágio ou direto (P-020); ganha/perdida apenas no
 * último estágio (P-021); motivo obrigatório em perda (P-022); histórico
 * imutável por movimentação (P-024). Tudo isolado pela empresa ativa.
 */
@Service
public class OpportunityService implements OpportunityUseCase {

    private static final int MAX_PENDING_SHOWN = 5;

    private final OpportunityRepository opportunityRepository;
    private final PipelineRepository pipelineRepository;
    private final StageRepository stageRepository;
    private final ContactRepository contactRepository;
    private final PipelineBoardRepository board;
    private final OpportunityEventRepository events;
    private final OpportunityReasonRepository reasons;
    private final OpportunityDetailsRepository details;
    private final PlaybookRepository playbooks;
    private final TenantAuditRecorder auditor;
    private final EventPublisher eventPublisher;

    public OpportunityService(OpportunityRepository opportunityRepository,
                              PipelineRepository pipelineRepository,
                              StageRepository stageRepository,
                              ContactRepository contactRepository,
                              PipelineBoardRepository board,
                              OpportunityEventRepository events,
                              OpportunityReasonRepository reasons,
                              OpportunityDetailsRepository details,
                              PlaybookRepository playbooks,
                              TenantAuditRecorder auditor,
                              EventPublisher eventPublisher) {
        this.opportunityRepository = opportunityRepository;
        this.pipelineRepository = pipelineRepository;
        this.stageRepository = stageRepository;
        this.contactRepository = contactRepository;
        this.board = board;
        this.events = events;
        this.reasons = reasons;
        this.details = details;
        this.playbooks = playbooks;
        this.auditor = auditor;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public OpportunityResponse create(UUID companyId, UUID pipelineId, CreateOpportunityRequest request, UUID createdBy) {
        try {
            TenantContext.setCompanyId(companyId);
            requireOwnedPipeline(companyId, pipelineId);
            requireOwnedActiveContact(companyId, request.contactId());
            List<Stage> stages = orderedStages(pipelineId);
            if (stages.isEmpty()) {
                throw new PipelineValidationException("Pipeline sem estágios não pode receber oportunidades.");
            }
            Stage first = stages.stream().min(Comparator.comparingInt(Stage::getOrderNum))
                    .orElseThrow(() -> new StageNotFoundException(pipelineId));

            Opportunity opportunity = Opportunity.create(companyId, request.title(), request.value(),
                    request.contactId(), pipelineId, first.getId(), request.assignedTo(),
                    request.expectedCloseDate(), request.notes());
            opportunityRepository.save(opportunity);
            board.assignNumber(companyId, opportunity.getId());
            board.place(companyId, opportunity.getId(), first.getId(), null, opportunity.getCreatedAt());

            recordHistory(opportunity.getId(), null, first.getId(), createdBy,
                    "Oportunidade criada no estágio " + first.getName());
            events.add(companyId, opportunity.getId(), createdBy,
                    Entry.stage(OpportunityEventType.CREATED, null, first, null));
            auditor.record(companyId, AuditAction.CREATE, AuditModule.PIPELINE, "Opportunity",
                    opportunity.getId().toString(), "Oportunidade criada: " + opportunity.getTitle(),
                    createdBy, Map.of("pipelineId", pipelineId.toString()));
            eventPublisher.publish(WorkflowTriggerEvent.opportunityCreated(companyId, opportunity.getId(),
                    opportunity.getContactId(), first.getName(), opportunity.getValue()));

            OpportunityResponse integrationResult = toResponse(opportunity, first);
            com.becommerce.crm.shared.integration.IntegrationEvents.emit(companyId, "deal.created", com.becommerce.crm.shared.integration.IntegrationEvents.data("deal", integrationResult), com.becommerce.crm.shared.integration.IntegrationEvent.Scope.deal(integrationResult.pipelineId(), integrationResult.stageId(), integrationResult.assignedTo()));
            return integrationResult;
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public OpportunityResponse getById(UUID companyId, UUID opportunityId) {
        try {
            TenantContext.setCompanyId(companyId);
            Opportunity opportunity = requireOwned(companyId, opportunityId);
            return toResponse(opportunity, stageOf(companyId, opportunity.getStageId()));
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public OpportunityResponse update(UUID companyId, UUID opportunityId, UpdateOpportunityRequest request, UUID changedBy) {
        try {
            TenantContext.setCompanyId(companyId);
            board.lockByOpportunity(companyId, opportunityId);
            Opportunity opportunity = requireOwned(companyId, opportunityId);
            String title = opportunity.getTitle();
            BigDecimal value = opportunity.getValue();
            UUID assignee = opportunity.getAssignedTo();
            LocalDateTime closeDate = opportunity.getExpectedCloseDate();
            opportunity.update(request.title(), request.value(), request.clearValue(), request.assignedTo(),
                    request.expectedCloseDate(), request.notes());
            opportunityRepository.save(opportunity);
            recordChange(opportunity, changedBy, OpportunityEventType.TITLE, title, opportunity.getTitle());
            if (!sameValue(value, opportunity.getValue())) {
                recordChange(opportunity, changedBy, OpportunityEventType.VALUE, plain(value),
                        plain(opportunity.getValue()));
            }
            if (!Objects.equals(assignee, opportunity.getAssignedTo())) {
                recordChange(opportunity, changedBy, OpportunityEventType.ASSIGNEE, events.personName(assignee),
                        events.personName(opportunity.getAssignedTo()));
            }
            recordChange(opportunity, changedBy, OpportunityEventType.CLOSE_DATE, day(closeDate),
                    day(opportunity.getExpectedCloseDate()));

            auditor.record(companyId, AuditAction.UPDATE, AuditModule.PIPELINE, "Opportunity",
                    opportunity.getId().toString(), "Oportunidade atualizada: " + opportunity.getTitle(),
                    changedBy, null);

            return toResponse(opportunity, stageOf(companyId, opportunity.getStageId()));
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public OpportunityResponse move(UUID companyId, UUID opportunityId, MoveOpportunityRequest request, UUID changedBy) {
        try {
            TenantContext.setCompanyId(companyId);
            board.lockByOpportunity(companyId, opportunityId);
            Opportunity opportunity = requireOwned(companyId, opportunityId);
            if (request.fromStageId() != null && !request.fromStageId().equals(opportunity.getStageId())) {
                throw new PipelineConflictException("Outra pessoa já moveu esta oportunidade. Confira o quadro.");
            }
            List<Stage> stages = orderedStages(opportunity.getPipelineId());
            int currentIndex = indexOf(stages, opportunity.getStageId());
            int targetIndex = targetIndex(request, stages, currentIndex);
            Stage current = stages.get(currentIndex);
            Stage target = stages.get(targetIndex);
            if (targetIndex > currentIndex) {
                // Pular etapas não dispensa os passos obrigatórios delas.
                requireStepsDone(companyId, opportunity, stages.subList(currentIndex, targetIndex), "avançar");
            }
            opportunity.moveTo(target.getId());
            if (targetIndex == currentIndex) {
                // Só mudou de lugar na coluna: não é movimentação do funil.
                board.place(companyId, opportunityId, target.getId(), request.afterId(), null);
                return toResponse(opportunity, target);
            }
            opportunityRepository.save(opportunity);
            board.place(companyId, opportunityId, target.getId(), request.afterId(), LocalDateTime.now());
            recordHistory(opportunity.getId(), current.getId(), target.getId(), changedBy,
                    request.note() != null ? request.note()
                            : (targetIndex > currentIndex ? "Avançou" : "Regrediu") + " para " + target.getName());
            events.add(companyId, opportunityId, changedBy,
                    Entry.stage(OpportunityEventType.STAGE, current, target, request.note()));

            auditor.record(companyId, AuditAction.UPDATE, AuditModule.PIPELINE, "Opportunity",
                    opportunity.getId().toString(),
                    "Oportunidade movida: " + current.getName() + " → " + target.getName(),
                    changedBy, null);
            eventPublisher.publish(WorkflowTriggerEvent.opportunityStageChanged(companyId, opportunity.getId(),
                    opportunity.getContactId(), target.getName(), opportunity.getValue()));

            OpportunityResponse integrationResult = toResponse(opportunity, target);
            com.becommerce.crm.shared.integration.IntegrationEvents.emit(companyId, "deal.stage_changed", com.becommerce.crm.shared.integration.IntegrationEvents.data("deal", integrationResult), com.becommerce.crm.shared.integration.IntegrationEvent.Scope.deal(integrationResult.pipelineId(), integrationResult.stageId(), integrationResult.assignedTo()));
            return integrationResult;
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public OpportunityResponse markWon(UUID companyId, UUID opportunityId, MarkWonRequest request, UUID changedBy) {
        try {
            TenantContext.setCompanyId(companyId);
            board.lockByOpportunity(companyId, opportunityId);
            Opportunity opportunity = requireOwned(companyId, opportunityId);
            requireLastStage(opportunity);
            Stage current = stageOf(companyId, opportunity.getStageId());
            requireStepsDone(companyId, opportunity, List.of(current), "ganhar");
            OpportunityReason reason = request == null ? null : reason(companyId, ReasonKind.WON, request.reasonId());
            opportunity.markWon(LocalDateTime.now());
            opportunityRepository.save(opportunity);
            events.setReason(companyId, opportunityId, reason);
            events.add(companyId, opportunityId, changedBy, Entry.stage(OpportunityEventType.WON, current, current,
                    reasonText(reason, request == null ? null : request.note())));
            recordHistory(opportunity.getId(), current.getId(), current.getId(), changedBy,
                    "Oportunidade ganha (" + opportunity.getValue() + ")");

            auditor.record(companyId, AuditAction.UPDATE, AuditModule.PIPELINE, "Opportunity",
                    opportunity.getId().toString(), "Oportunidade ganha: " + opportunity.getTitle(),
                    changedBy, Map.of("value", String.valueOf(plain(opportunity.getValue()))));
            eventPublisher.publish(WorkflowTriggerEvent.opportunityWon(companyId, opportunity.getId(),
                    opportunity.getContactId(), current.getName(), opportunity.getValue()));

            OpportunityResponse integrationResult = toResponse(opportunity, current);
            com.becommerce.crm.shared.integration.IntegrationEvents.emit(companyId, "deal.won", com.becommerce.crm.shared.integration.IntegrationEvents.data("deal", integrationResult), com.becommerce.crm.shared.integration.IntegrationEvent.Scope.deal(integrationResult.pipelineId(), integrationResult.stageId(), integrationResult.assignedTo()));
            return integrationResult;
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public OpportunityResponse markLost(UUID companyId, UUID opportunityId, MarkLostRequest request, UUID changedBy) {
        try {
            TenantContext.setCompanyId(companyId);
            if (!request.isReasonInformed()) {
                throw new PipelineValidationException("O motivo da perda é obrigatório.");
            }
            board.lockByOpportunity(companyId, opportunityId);
            Opportunity opportunity = requireOwned(companyId, opportunityId);
            // Perda pode ser registrada em qualquer etapa; ganho só na última.
            Stage current = stageOf(companyId, opportunity.getStageId());
            OpportunityReason reason = reason(companyId, ReasonKind.LOST, request.reasonId());
            String lossReason = reasonText(reason, request.lossReason());
            opportunity.markLost(lossReason, LocalDateTime.now());
            opportunityRepository.save(opportunity);
            events.setReason(companyId, opportunityId, reason);
            events.add(companyId, opportunityId, changedBy,
                    Entry.stage(OpportunityEventType.LOST, current, current, lossReason));
            recordHistory(opportunity.getId(), current.getId(), current.getId(), changedBy,
                    "Oportunidade perdida: " + lossReason);

            auditor.record(companyId, AuditAction.UPDATE, AuditModule.PIPELINE, "Opportunity",
                    opportunity.getId().toString(), "Oportunidade perdida: " + opportunity.getTitle(),
                    changedBy, Map.of("lossReason", lossReason));
            eventPublisher.publish(WorkflowTriggerEvent.opportunityLost(companyId, opportunity.getId(),
                    opportunity.getContactId(), current.getName(), opportunity.getValue()));

            OpportunityResponse integrationResult = toResponse(opportunity, current);
            com.becommerce.crm.shared.integration.IntegrationEvents.emit(companyId, "deal.lost", com.becommerce.crm.shared.integration.IntegrationEvents.data("deal", integrationResult), com.becommerce.crm.shared.integration.IntegrationEvent.Scope.deal(integrationResult.pipelineId(), integrationResult.stageId(), integrationResult.assignedTo()));
            return integrationResult;
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public OpportunityResponse reopen(UUID companyId, UUID opportunityId, UUID changedBy) {
        try {
            TenantContext.setCompanyId(companyId);
            board.lockByOpportunity(companyId, opportunityId);
            Opportunity opportunity = requireOwned(companyId, opportunityId);
            Stage stage = stageOf(companyId, opportunity.getStageId());
            opportunity.reopen();
            opportunityRepository.save(opportunity);
            events.setReason(companyId, opportunityId, null);
            board.place(companyId, opportunityId, stage.getId(), null, LocalDateTime.now());
            events.add(companyId, opportunityId, changedBy,
                    Entry.stage(OpportunityEventType.REOPENED, stage, stage, null));
            auditor.record(companyId, AuditAction.UPDATE, AuditModule.PIPELINE, "Opportunity",
                    opportunityId.toString(), "Oportunidade reaberta: " + opportunity.getTitle(), changedBy, null);
            return toResponse(opportunity, stage);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<OpportunityEvent> events(UUID companyId, UUID opportunityId) {
        try {
            TenantContext.setCompanyId(companyId);
            requireOwned(companyId, opportunityId);
            return events.find(companyId, opportunityId);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public void delete(UUID companyId, UUID opportunityId) {
        try {
            TenantContext.setCompanyId(companyId);
            Opportunity opportunity = requireOwned(companyId, opportunityId);
            opportunityRepository.delete(opportunity);

            auditor.record(companyId, AuditAction.DELETE, AuditModule.PIPELINE, "Opportunity",
                    opportunityId.toString(), "Oportunidade excluída: " + opportunity.getTitle(),
                    null, null);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<OpportunityResponse> listByPipeline(UUID companyId, UUID pipelineId) {
        try {
            TenantContext.setCompanyId(companyId);
            requireOwnedPipeline(companyId, pipelineId);
            Map<UUID, Stage> stageById = new java.util.HashMap<>();
            orderedStages(pipelineId).forEach(s -> stageById.put(s.getId(), s));
            return opportunityRepository.findByPipelineId(pipelineId).stream()
                    .map(o -> toResponse(o, stageById.get(o.getStageId())))
                    .toList();
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<OpportunityResponse> search(UUID companyId, OpportunityStatus status, UUID pipelineId,
                                            UUID contactId, UUID stageId, UUID assignedTo, int limit) {
        try {
            TenantContext.setCompanyId(companyId);
            Map<UUID, Stage> stageById = new java.util.HashMap<>();
            stageRepository.findByCompanyId(companyId).forEach(s -> stageById.put(s.getId(), s));

            return opportunityRepository.findByCompanyId(companyId).stream()
                    .filter(o -> status == null || o.getStatus() == status)
                    .filter(o -> pipelineId == null || pipelineId.equals(o.getPipelineId()))
                    .filter(o -> contactId == null || contactId.equals(o.getContactId()))
                    .filter(o -> stageId == null || stageId.equals(o.getStageId()))
                    .filter(o -> assignedTo == null || assignedTo.equals(o.getAssignedTo()))
                    .sorted(Comparator.comparing(Opportunity::getUpdatedAt,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .limit(Math.max(1, limit))
                    .map(o -> toResponse(o, stageById.get(o.getStageId())))
                    .toList();
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<OpportunityHistoryResponse> history(UUID companyId, UUID opportunityId) {
        try {
            TenantContext.setCompanyId(companyId);
            requireOwned(companyId, opportunityId);
            return opportunityRepository.findHistoryByOpportunityId(opportunityId).stream()
                    .map(h -> new OpportunityHistoryResponse(h.getId(), h.getOpportunityId(),
                            h.getFromStageId(), h.getToStageId(), h.getChangedBy(),
                            h.getChangedAt(), h.getNote()))
                    .toList();
        } finally {
            TenantContext.clear();
        }
    }

    private void requireOwnedPipeline(UUID companyId, UUID pipelineId) {
        Pipeline pipeline = pipelineRepository.findById(pipelineId)
                .orElseThrow(() -> new PipelineNotFoundException(pipelineId));
        if (!pipeline.getCompanyId().equals(companyId)) {
            throw new PipelineNotFoundException(pipelineId);
        }
    }

    private void requireOwnedActiveContact(UUID companyId, UUID contactId) {
        Contact contact = contactRepository.findById(contactId)
                .orElseThrow(() -> new ContactNotFoundException(contactId));
        if (!contact.getCompanyId().equals(companyId) || !contact.isActive()) {
            throw new ContactNotFoundException(contactId);
        }
    }

    private Opportunity requireOwned(UUID companyId, UUID opportunityId) {
        Opportunity opportunity = opportunityRepository.findById(opportunityId)
                .orElseThrow(() -> new OpportunityNotFoundException(opportunityId));
        if (!opportunity.getCompanyId().equals(companyId)) {
            throw new OpportunityNotFoundException(opportunityId);
        }
        return opportunity;
    }

    private void requireLastStage(Opportunity opportunity) {
        List<Stage> stages = orderedStages(opportunity.getPipelineId());
        Stage last = stages.stream().max(Comparator.comparingInt(Stage::getOrderNum))
                .orElseThrow(() -> new PipelineValidationException("Pipeline sem estágios."));
        if (!opportunity.getStageId().equals(last.getId())) {
            throw new PipelineValidationException(
                    "Oportunidade só pode ser concluída (ganha/perdida) no último estágio.");
        }
    }

    private List<Stage> orderedStages(UUID pipelineId) {
        return stageRepository.findByPipelineIdOrdered(pipelineId);
    }

    private int targetIndex(MoveOpportunityRequest request, List<Stage> stages, int currentIndex) {
        if (request.stageId() != null) {
            return indexOf(stages, request.stageId());
        }
        if (request.direction() == MoveDirection.ADVANCE) {
            if (currentIndex >= stages.size() - 1) {
                throw new PipelineValidationException(
                        "Oportunidade já está no último estágio; conclua como ganha ou perdida.");
            }
            return currentIndex + 1;
        }
        if (currentIndex <= 0) {
            throw new PipelineValidationException("Oportunidade já está no primeiro estágio.");
        }
        return currentIndex - 1;
    }

    private int indexOf(List<Stage> stages, UUID stageId) {
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i).getId().equals(stageId)) {
                return i;
            }
        }
        throw new PipelineValidationException("Esta etapa não pertence ao funil da oportunidade.");
    }

    private Stage stageOf(UUID companyId, UUID stageId) {
        Stage stage = stageRepository.findById(stageId)
                .orElseThrow(() -> new StageNotFoundException(stageId));
        if (!stage.getCompanyId().equals(companyId)) {
            throw new StageNotFoundException(stageId);
        }
        return stage;
    }

    private void requireStepsDone(UUID companyId, Opportunity opportunity, List<Stage> stages, String action) {
        if (opportunity.getStatus() != OpportunityStatus.OPEN) {
            return;
        }
        List<String> pending = playbooks.pendingSteps(companyId, opportunity.getId(),
                stages.stream().map(Stage::getId).toList());
        if (!pending.isEmpty()) {
            String more = pending.size() > MAX_PENDING_SHOWN ? " e mais " + (pending.size() - MAX_PENDING_SHOWN) : "";
            throw new PipelineValidationException("Falta cumprir antes de " + action + ": "
                    + pending.stream().limit(MAX_PENDING_SHOWN).collect(Collectors.joining("; ")) + more + ".");
        }
    }

    private OpportunityReason reason(UUID companyId, ReasonKind kind, UUID reasonId) {
        return reasonId == null ? null : reasons.findActive(companyId, kind, reasonId)
                .orElseThrow(() -> new PipelineValidationException("Este motivo não existe mais. Escolha outro."));
    }

    /** Motivo da lista, observação ou "motivo: observação". */
    private static String reasonText(OpportunityReason reason, String note) {
        String clean = note == null || note.isBlank() ? null : note.trim();
        if (reason == null) {
            return clean;
        }
        return clean == null ? reason.name() : reason.name() + ": " + clean;
    }

    private void recordChange(Opportunity opportunity, UUID changedBy, OpportunityEventType type,
                              String from, String to) {
        if (!Objects.equals(from, to)) {
            events.add(opportunity.getCompanyId(), opportunity.getId(), changedBy, Entry.change(type, from, to));
        }
    }

    private static String day(LocalDateTime date) {
        return date == null ? null : date.toLocalDate().toString();
    }

    private void recordHistory(UUID opportunityId, UUID fromStageId, UUID toStageId,
                               UUID changedBy, String note) {
        opportunityRepository.saveHistory(
                OpportunityHistory.create(opportunityId, fromStageId, toStageId, changedBy, note));
    }

    private static OpportunityResponse toResponse(Opportunity o, Stage stage) {
        int probability = stage != null ? stage.getProbability() : 0;
        String stageName = stage != null ? stage.getName() : null;
        return new OpportunityResponse(o.getId(), o.getCompanyId(), o.getTitle(), o.getValue(),
                o.getContactId(), o.getPipelineId(), o.getStageId(), stageName, probability,
                o.getAssignedTo(), o.getExpectedCloseDate(), o.getStatus(), o.getWonAt(), o.getLostAt(),
                o.getLossReason(), o.getNotes(), o.getCreatedAt(), o.getUpdatedAt());
    }

    private static boolean sameValue(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    private static String plain(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
