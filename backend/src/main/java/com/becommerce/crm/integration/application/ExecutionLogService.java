package com.becommerce.crm.integration.application;

import com.becommerce.crm.integration.application.IntegrationDtos.ExecutionLog;
import com.becommerce.crm.integration.infrastructure.IntegrationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Histórico unificado das integrações e o expurgo diário. */
@Service
public class ExecutionLogService {

    public static final String OUTBOUND = "OUTBOUND";
    public static final String INBOUND_PARTNER = "INBOUND_PARTNER";

    private static final Logger log = LoggerFactory.getLogger(ExecutionLogService.class);

    private final IntegrationRepository repository;
    private final int outboundDays;
    private final int inboundDays;

    public ExecutionLogService(IntegrationRepository repository,
                               @Value("${integrations.logs.outbound-days:30}") int outboundDays,
                               @Value("${integrations.logs.inbound-days:7}") int inboundDays) {
        this.repository = repository;
        this.outboundDays = outboundDays;
        this.inboundDays = inboundDays;
    }

    /**
     * Grava numa transação própria: o registro fica mesmo se a operação que o
     * gerou for desfeita (ex.: passo de fluxo que falhou). INBOUND_PARTNER sempre
     * passa pelo {@link PayloadSanitizer} (sem texto de mensagem).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(UUID companyId, String direction, UUID sourceId, String sourceName, String target,
                       Integer httpStatus, boolean success, Integer durationMs, String error, Object payload) {
        Object safe = PayloadSanitizer.sanitize(payload);
        String text = safe == null ? null : repository.writeJson(safe);
        if (text != null && text.length() > 32_000) {
            text = repository.writeJson(java.util.Map.of("aviso", "Conteúdo grande demais para o histórico."));
        }
        String json = text;
        IntegrationTenant.in(companyId, () -> {
            repository.insertLog(companyId, direction, sourceId, truncate(sourceName, 120), truncate(target, 2000),
                    httpStatus, success, durationMs, truncate(error, 500), json);
            return null;
        });
    }

    @Transactional(readOnly = true)
    public List<ExecutionLog> list(UUID companyId, String direction, int page, int size) {
        int limit = Math.max(1, Math.min(size, 100));
        int offset = Math.max(0, page) * limit;
        String dir = OUTBOUND.equals(direction) || INBOUND_PARTNER.equals(direction) ? direction : null;
        return IntegrationTenant.in(companyId, () -> repository.listLogs(companyId, dir, limit, offset));
    }

    /** Todo dia às 03:30: OUTBOUND com mais de 30 dias e INBOUND_PARTNER com mais de 7. */
    @Scheduled(cron = "${integrations.logs.purge-cron:0 30 3 * * *}")
    @Transactional
    public void purge() {
        int deleted = repository.purgeLogs(outboundDays, inboundDays);
        if (deleted > 0) {
            log.info("[INTEGRACOES] expurgo do histórico: {} registros removidos", deleted);
        }
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
