package com.becommerce.crm.automation.ai.application.port.output;

import com.becommerce.crm.automation.ai.domain.AgentSettings;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Configuração completa do agente (colunas V203 de agent_profiles) e métricas por agente. */
public interface AgentSettingsRepository {

    Optional<AgentSettings> find(UUID companyId, UUID agentProfileId);

    /** Grava tudo, inclusive o status, e mantém {@code is_active} em sincronia. */
    void save(UUID companyId, UUID agentProfileId, AgentSettings settings);

    void updateStatus(UUID companyId, UUID agentProfileId, String status);

    void markTested(UUID companyId, UUID agentProfileId);

    /** Tira o agente dos números (ex.: ao passar para "só em fluxos"). */
    void unlinkChannels(UUID companyId, UUID agentProfileId);

    /** Conversas e resolvidas só pela IA nos últimos {@code days} dias, por agente. */
    Map<UUID, Metrics> metrics(UUID companyId, int days);

    /** Horário comercial da conta: a política de SLA padrão (sem setor). */
    Optional<BusinessHours> businessHours(UUID companyId);

    record Metrics(long conversations, long resolvedByAi) {
    }

    record BusinessHours(LocalTime start, LocalTime end, Set<DayOfWeek> days) {

        public boolean isOpen(java.time.ZonedDateTime now) {
            if (!days.contains(now.getDayOfWeek())) {
                return false;
            }
            LocalTime t = now.toLocalTime();
            return !t.isBefore(start) && t.isBefore(end);
        }
    }
}
