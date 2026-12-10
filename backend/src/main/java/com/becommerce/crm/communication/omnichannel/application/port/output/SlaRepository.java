package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.domain.SlaClock;
import com.becommerce.crm.communication.omnichannel.domain.SlaPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SlaRepository {

    /** Políticas da empresa, a padrão primeiro. */
    List<SlaPolicy> findPolicies(UUID companyId);

    /** Desde quando a empresa tem prazo ativo, sem interrupção. */
    Optional<LocalDateTime> activeSince(UUID companyId);

    /** Cria ou substitui. {@code active_since} só muda quando a política passa a ficar ligada. */
    void savePolicy(UUID companyId, SlaPolicy policy, LocalDateTime now);

    boolean deleteQueuePolicy(UUID companyId, UUID queueId);

    /** Protocolo aberto e o que define se o relógio anda. */
    record OpenTicket(UUID id, UUID conversationId, UUID queueId, UUID assigneeId, String customer,
                      boolean withAssistant, LocalDateTime snoozedUntil, SlaClock clock) {
    }

    List<OpenTicket> findOpenTickets(UUID companyId, LocalDateTime now);

    Optional<OpenTicket> findOpenTicket(UUID companyId, UUID conversationId, LocalDateTime now);

    /** Grava se ninguém mudou os níveis desde a leitura; {@code false} se mudou. */
    boolean saveClock(UUID companyId, UUID ticketId, SlaClock before, SlaClock after);
}
