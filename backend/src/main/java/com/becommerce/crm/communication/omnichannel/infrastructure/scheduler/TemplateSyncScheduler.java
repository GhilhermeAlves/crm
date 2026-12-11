package com.becommerce.crm.communication.omnichannel.infrastructure.scheduler;

import com.becommerce.crm.communication.omnichannel.application.service.ChannelTemplateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Busca na Meta os modelos dos canais que pediram atualização e, uma vez por dia, os dos demais. */
@Component
public class TemplateSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(TemplateSyncScheduler.class);
    private static final int MAX_PER_TICK = 20;

    private final ChannelTemplateService service;
    private final NamedParameterJdbcTemplate jdbc;

    public TemplateSyncScheduler(ChannelTemplateService service, NamedParameterJdbcTemplate jdbc) {
        this.service = service;
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "${omnichannel.templates.interval-ms:10000}")
    public void sync() {
        List<UUID[]> due = jdbc.query(
                "SELECT channel_id, company_id FROM app.omnichannel_due_template_syncs(:staleBefore, :limit)",
                Map.of("staleBefore", Timestamp.valueOf(LocalDateTime.now().minusDays(1)), "limit", MAX_PER_TICK),
                (rs, n) -> new UUID[]{rs.getObject("company_id", UUID.class), rs.getObject("channel_id", UUID.class)});
        for (UUID[] item : due) {
            try {
                service.sync(item[0], item[1]);
            } catch (RuntimeException e) {
                log.error("Falha ao atualizar modelos (company={}, channel={}): {}", item[0], item[1], e.getMessage());
            }
        }
    }
}
