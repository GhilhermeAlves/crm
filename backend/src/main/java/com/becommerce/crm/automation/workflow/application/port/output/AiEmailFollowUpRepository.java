package com.becommerce.crm.automation.workflow.application.port.output;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Follow-ups de e-mail (V221): um por workflow + negócio + etapa. */
public interface AiEmailFollowUpRepository {

    record FollowUp(UUID id, UUID companyId, UUID workflowId, UUID opportunityId, UUID stageId, UUID contactId,
                    UUID agentProfileId, String objective, int sends, int maxSends, int everyHours,
                    LocalDateTime nextAt, String lastSubject, int failures, String status, String stopReason) {

        public FollowUp sent(String subject, LocalDateTime now) {
            int n = sends + 1;
            boolean done = n >= maxSends;
            return new FollowUp(id, companyId, workflowId, opportunityId, stageId, contactId, agentProfileId,
                    objective, n, maxSends, everyHours, done ? nextAt : now.plusHours(everyHours), subject, 0,
                    done ? "CONCLUIDO" : "ATIVO", null);
        }

        public FollowUp stopped(String reason) {
            return new FollowUp(id, companyId, workflowId, opportunityId, stageId, contactId, agentProfileId,
                    objective, sends, maxSends, everyHours, nextAt, lastSubject, failures, "PARADO", reason);
        }

        /** Mesma linha com next_at em 1h: trava salva antes de chamar a IA. */
        public FollowUp leased(LocalDateTime now) {
            return new FollowUp(id, companyId, workflowId, opportunityId, stageId, contactId, agentProfileId,
                    objective, sends, maxSends, everyHours, now.plusHours(1), lastSubject, failures, status, stopReason);
        }

        public FollowUp failed(LocalDateTime now) {
            return new FollowUp(id, companyId, workflowId, opportunityId, stageId, contactId, agentProfileId,
                    objective, sends, maxSends, everyHours, now.plusHours(1), lastSubject, failures + 1, status, null);
        }
    }

    record OpportunityState(UUID stageId, String status, UUID contactId) {
    }

    /** Cria o follow-up; vazio se já existe um para (workflow, negócio, etapa). */
    Optional<FollowUp> start(FollowUp followUp);

    List<FollowUp> due(UUID companyId, int limit);

    void save(FollowUp followUp);

    /** Empresas com follow-up vencido (função SQL sem tenant). */
    List<UUID> dueCompanies();

    Optional<OpportunityState> opportunity(UUID companyId, UUID opportunityId);

    boolean workflowActive(UUID companyId, UUID workflowId);
}
