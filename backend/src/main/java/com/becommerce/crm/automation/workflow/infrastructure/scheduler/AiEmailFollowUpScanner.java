package com.becommerce.crm.automation.workflow.infrastructure.scheduler;

import com.becommerce.crm.automation.workflow.application.port.output.AiEmailFollowUpRepository;
import com.becommerce.crm.automation.workflow.application.service.AiEmailFollowUpService;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * De 5 em 5 min: envia os follow-ups por e-mail vencidos (até 50 por empresa por rodada).
 * O trabalho (IA + SMTP) roda numa thread própria: o @Scheduled só entrega a rodada e libera o
 * agendador compartilhado. Se a rodada anterior ainda estiver rodando, esta é pulada.
 */
@Component
public class AiEmailFollowUpScanner {

    static final int PER_COMPANY = 50;
    private static final Logger log = LoggerFactory.getLogger(AiEmailFollowUpScanner.class);

    private final AiEmailFollowUpRepository repo;
    private final AiEmailFollowUpService service;
    private final ExecutorService executor;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Autowired
    public AiEmailFollowUpScanner(AiEmailFollowUpRepository repo, AiEmailFollowUpService service) {
        this(repo, service, Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "ai-email-followup");
            t.setDaemon(true);
            return t;
        }));
    }

    AiEmailFollowUpScanner(AiEmailFollowUpRepository repo, AiEmailFollowUpService service,
                           ExecutorService executor) {
        this.repo = repo;
        this.service = service;
        this.executor = executor;
    }

    @Scheduled(cron = "${workflow.ai-email.cron:0 */5 * * * *}")
    public void run() {
        if (!running.compareAndSet(false, true)) {
            log.info("Rodada anterior de follow-up por e-mail ainda em andamento: pulando esta.");
            return;
        }
        try {
            executor.execute(() -> {
                try {
                    round();
                } catch (RuntimeException e) {
                    log.warn("Rodada de follow-up por e-mail falhou: {}", e.getMessage());
                } finally {
                    running.set(false);
                }
            });
        } catch (RejectedExecutionException e) {
            running.set(false);
            log.warn("Rodada de follow-up por e-mail não iniciada: {}", e.getMessage());
        }
    }

    void round() {
        for (UUID companyId : repo.dueCompanies()) {
            try {
                TenantContext.setCompanyId(companyId);
                for (AiEmailFollowUpRepository.FollowUp f : repo.due(companyId, PER_COMPANY)) {
                    try {
                        service.process(f);
                    } catch (RuntimeException e) {
                        log.warn("Follow-up por e-mail falhou (company={}, followUp={}): {}",
                                companyId, f.id(), e.getMessage());
                    }
                }
            } catch (RuntimeException e) {
                log.warn("Follow-ups por e-mail da empresa {} falharam: {}", companyId, e.getMessage());
            } finally {
                TenantContext.clear();
            }
        }
    }

    @PreDestroy
    void shutdown() throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
            executor.shutdownNow();
        }
    }
}
