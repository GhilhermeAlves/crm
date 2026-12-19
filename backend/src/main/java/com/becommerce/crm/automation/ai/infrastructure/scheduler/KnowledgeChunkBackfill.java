package com.becommerce.crm.automation.ai.infrastructure.scheduler;

import com.becommerce.crm.automation.ai.application.service.KnowledgeService;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Divide em trechos (V216) os documentos da base que ainda não têm: os gravados antes da V216 e algum que
 * tenha falhado na gravação. Busca em todas as empresas pela função SECURITY DEFINER
 * {@code app.knowledge_chunk_candidates} (mesmo padrão do CampaignScheduler) e processa com o tenant de
 * cada empresa. Sem candidatos, a rodada é só uma consulta.
 */
@Component
public class KnowledgeChunkBackfill {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeChunkBackfill.class);
    static final int MAX_PER_TICK = 50;

    private final KnowledgeService knowledge;
    private final NamedParameterJdbcTemplate jdbc;

    public KnowledgeChunkBackfill(KnowledgeService knowledge, NamedParameterJdbcTemplate jdbc) {
        this.knowledge = knowledge;
        this.jdbc = jdbc;
    }

    @Scheduled(initialDelayString = "${ai.knowledge.chunk-backfill.initial-delay-ms:60000}",
            fixedDelayString = "${ai.knowledge.chunk-backfill.interval-ms:300000}")
    public void run() {
        List<Candidate> pending;
        try {
            pending = jdbc.query("SELECT document_id, company_id FROM app.knowledge_chunk_candidates(:limit)",
                    Map.of("limit", MAX_PER_TICK), (rs, n) -> new Candidate(
                            rs.getObject("document_id", UUID.class), rs.getObject("company_id", UUID.class)));
        } catch (RuntimeException e) {
            log.warn("[KNOWLEDGE] não foi possível listar documentos sem trechos: {}", e.getMessage());
            return;
        }
        int done = 0;
        for (Candidate c : pending) {
            try {
                if (knowledge.rechunk(c.companyId(), c.documentId())) {
                    done++;
                }
            } catch (RuntimeException e) {
                log.warn("[KNOWLEDGE] falha ao dividir o documento {} (company={}): {}", c.documentId(),
                        c.companyId(), e.getMessage());
            } finally {
                TenantContext.clear();
            }
        }
        if (done > 0) {
            log.info("[KNOWLEDGE] {} documento(s) divididos em trechos", done);
        }
    }

    private record Candidate(UUID documentId, UUID companyId) {
    }
}
