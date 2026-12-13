package com.becommerce.crm.automation.ai.application.port.output;

import com.becommerce.crm.automation.ai.domain.AiInsight;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistência dos insights proativos de IA (fila/SLA). Protegida por RLS. */
public interface AiInsightRepository {

    /** Insights que ainda podem ser exibidos (não resolvidos), mais recentes primeiro. */
    List<AiInsight> findActive(UUID companyId);

    Optional<AiInsight> findById(UUID companyId, UUID id);

    /** Insight aberto do tipo informado — usado para atualizar em vez de duplicar. */
    Optional<AiInsight> findOpenByType(UUID companyId, String type);

    /** Insight mais recente do tipo (qualquer status) — preserva snooze/mute no refresh. */
    Optional<AiInsight> findLatestByType(UUID companyId, String type);

    AiInsight save(AiInsight insight);
}
