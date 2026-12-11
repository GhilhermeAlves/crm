package com.becommerce.crm.communication.omnichannel.infrastructure.scheduler;

import com.becommerce.crm.communication.omnichannel.application.service.PendingMessageRecoveryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Busca as mensagens presas de todas as empresas (função SECURITY DEFINER da V174) e
 * trata cada uma no contexto da sua empresa. Rodar em várias instâncias é seguro: a
 * reserva no banco impede envio em dobro.
 */
@Component
public class PendingMessageRecoveryScheduler {

    private static final Logger log = LoggerFactory.getLogger(PendingMessageRecoveryScheduler.class);
    private static final int MAX_PER_TICK = 100;

    private final PendingMessageRecoveryService recoveryService;
    private final NamedParameterJdbcTemplate jdbc;

    public PendingMessageRecoveryScheduler(PendingMessageRecoveryService recoveryService,
                                           NamedParameterJdbcTemplate jdbc) {
        this.recoveryService = recoveryService;
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "${omnichannel.whatsapp.recovery-interval-ms:60000}")
    public void recoverStuckMessages() {
        LocalDateTime now = LocalDateTime.now();
        List<StuckMessage> stuck = jdbc.query("""
                        SELECT message_id, company_id, updated_at, send_claimed_at
                          FROM app.omnichannel_stuck_messages(:unclaimedBefore, :claimedBefore, :limit)
                        """,
                Map.of("unclaimedBefore", now.minus(PendingMessageRecoveryService.UNCLAIMED_AFTER),
                        "claimedBefore", now.minus(PendingMessageRecoveryService.CLAIMED_AFTER),
                        "limit", MAX_PER_TICK),
                (rs, n) -> new StuckMessage(rs.getObject("message_id", UUID.class),
                        rs.getObject("company_id", UUID.class),
                        rs.getObject("updated_at", LocalDateTime.class),
                        rs.getObject("send_claimed_at", LocalDateTime.class)));
        for (StuckMessage m : stuck) {
            try {
                recoveryService.recover(m.companyId(), m.messageId(), m.updatedAt(), m.claimedAt());
            } catch (RuntimeException e) {
                log.error("Falha ao recuperar mensagem {} (company={}): {}",
                        m.messageId(), m.companyId(), e.getMessage());
            }
        }
    }

    private record StuckMessage(UUID messageId, UUID companyId, LocalDateTime updatedAt, LocalDateTime claimedAt) {
    }
}
