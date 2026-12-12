package com.becommerce.crm.sales.pipeline.application.port.out;

import com.becommerce.crm.sales.pipeline.application.dto.EntryRule;
import com.becommerce.crm.sales.pipeline.application.dto.EntryRuleResponse.ChannelOption;
import com.becommerce.crm.sales.pipeline.application.dto.NewLeadsResponse;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Regras de entrada do funil e a fila de novos leads. */
public interface LeadEntryRepository {

    record ActiveRule(UUID pipelineId, EntryRule rule) {
    }

    record WaitingLead(UUID contactId, UUID assignedTo, String notes) {
    }

    Optional<EntryRule> find(UUID companyId, UUID pipelineId);

    void save(UUID companyId, UUID pipelineId, EntryRule rule);

    List<ChannelOption> channels(UUID companyId);

    /** Regra ligada que atende o canal; com mais de um funil, vale o mais antigo. */
    Optional<ActiveRule> findActive(UUID companyId, UUID channelId);

    /** Primeiro funil ativo da empresa: recebe os leads quando nenhuma regra ligada cobre o canal. */
    Optional<UUID> defaultPipeline(UUID companyId);

    /** Uma entrada por vez na empresa, até o fim da transação. */
    void lockEntry(UUID companyId);

    /** Contato ativo com este telefone em qualquer formato, no fixo ou no celular. */
    Optional<UUID> findContactByPhone(UUID companyId, String phone);

    /** Tem oportunidade em andamento ou concluída a partir de {@code closedSince}. */
    boolean hasOpportunity(UUID companyId, UUID contactId, LocalDateTime closedSince);

    /** Anota por onde o lead entrou, sem trocar o que já estava anotado. */
    void markEntry(UUID companyId, UUID contactId, UUID pipelineId, UUID channelId);

    /** Liga o contato à conversa que ainda não tem um. */
    void linkContact(UUID companyId, UUID conversationId, UUID contactId);

    NewLeadsResponse newLeads(UUID companyId, UUID pipelineId, int limit);

    /** Trava o lead que ainda pode virar oportunidade. */
    Optional<WaitingLead> lockWaiting(UUID companyId, UUID leadId);
}
