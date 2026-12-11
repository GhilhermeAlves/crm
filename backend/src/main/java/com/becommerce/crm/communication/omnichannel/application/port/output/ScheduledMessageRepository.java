package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.domain.SendSchedule;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScheduledMessageRepository {

    enum Status { ACTIVE, DONE, CANCELED, FAILED }

    /** {@code nextRunAt} fica nulo quando não há mais o que enviar. */
    record Scheduled(UUID id, UUID conversationId, String body, SendSchedule schedule, int occurrence,
                     LocalDateTime nextRunAt, Status status, String lastError, UUID createdBy,
                     String createdByName) {
    }

    void insert(UUID companyId, Scheduled message);

    /** As que ainda vão sair e as que falharam. */
    List<Scheduled> findVisible(UUID companyId, UUID conversationId);

    Optional<Scheduled> find(UUID companyId, UUID id);

    boolean cancel(UUID companyId, UUID conversationId, UUID id);

    /**
     * Passa para a próxima ocorrência ou encerra ({@code next} nulo). {@code false} se outro
     * processo já fez isso: quem perde a corrida não envia.
     */
    boolean advance(UUID companyId, Scheduled current, SendSchedule.Run next, Status status, String error,
                    LocalDateTime now);
}
