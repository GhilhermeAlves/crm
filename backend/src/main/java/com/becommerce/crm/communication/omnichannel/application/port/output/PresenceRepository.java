package com.becommerce.crm.communication.omnichannel.application.port.output;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface PresenceRepository {

    record Presence(UUID userId, boolean paused) {
    }

    /** Registra o sinal da tela; {@code paused} nulo mantém a situação. Devolve se está em pausa. */
    boolean touch(UUID companyId, UUID userId, Boolean paused, LocalDateTime now);

    /** Quem deu sinal depois de {@code since}. */
    List<Presence> findSeenAfter(UUID companyId, LocalDateTime since);
}
