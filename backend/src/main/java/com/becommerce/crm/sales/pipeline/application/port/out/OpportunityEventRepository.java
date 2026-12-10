package com.becommerce.crm.sales.pipeline.application.port.out;

import com.becommerce.crm.sales.pipeline.application.dto.OpportunityEvent;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityReason;
import com.becommerce.crm.sales.pipeline.domain.OpportunityEventType;
import com.becommerce.crm.sales.pipeline.domain.Stage;

import java.util.List;
import java.util.UUID;

/** Histórico completo da oportunidade. */
public interface OpportunityEventRepository {

    record Entry(OpportunityEventType type, String from, String to, UUID fromStageId, UUID toStageId, String note) {

        public static Entry change(OpportunityEventType type, String from, String to) {
            return new Entry(type, from, to, null, null, null);
        }

        public static Entry stage(OpportunityEventType type, Stage from, Stage to, String note) {
            return new Entry(type, from == null ? null : from.getName(), to.getName(),
                    from == null ? null : from.getId(), to.getId(), note);
        }
    }

    void add(UUID companyId, UUID opportunityId, UUID actorId, Entry entry);

    /** Do mais novo para o mais antigo. */
    List<OpportunityEvent> find(UUID companyId, UUID opportunityId);

    String personName(UUID userId);

    /** Motivo da lista usado ao concluir; nulo limpa. */
    void setReason(UUID companyId, UUID opportunityId, OpportunityReason reason);
}
