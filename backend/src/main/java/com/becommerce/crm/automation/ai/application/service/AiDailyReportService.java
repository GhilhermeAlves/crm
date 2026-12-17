package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AiDailyReportResponse;
import com.becommerce.crm.automation.ai.application.port.output.AiChatRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.port.output.AiQueueMetricsRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiQueueMetricsRepository.AiQueueMetrics;
import com.becommerce.crm.automation.ai.domain.AiConversation;
import com.becommerce.crm.automation.ai.domain.AiMessage;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Relatório do dia do Léo: sintetiza a operação (fila, SLA de 1ª resposta) em um
 * texto acionável e o entrega como uma conversa persistida do assistente, para
 * ficar no histórico e no atalho da sidebar.
 */
@Service
public class AiDailyReportService {

    private static final Logger log = LoggerFactory.getLogger(AiDailyReportService.class);

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final int SLA_WINDOW_DAYS = 30;
    private static final String FEATURE = "assistant.daily_report";
    private static final DateTimeFormatter DAY_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"));

    private final AiProvider aiProvider;
    private final AiChatRepository chatRepository;
    private final AiQueueMetricsRepository metrics;

    public AiDailyReportService(AiProvider aiProvider, AiChatRepository chatRepository,
                                AiQueueMetricsRepository metrics) {
        this.aiProvider = aiProvider;
        this.chatRepository = chatRepository;
        this.metrics = metrics;
    }

    @Transactional
    public AiDailyReportResponse generate(UUID companyId, UUID userId) {
        try {
            TenantContext.setCompanyId(companyId);
            AiQueueMetrics current = metrics.load(companyId,
                    LocalDateTime.now(ZONE).minusDays(SLA_WINDOW_DAYS));
            TenantContext.setCompanyId(companyId);

            String report = generateText(companyId, userId, current);
            TenantContext.setCompanyId(companyId);

            LocalDate today = LocalDate.now(ZONE);
            AiConversation conversation = chatRepository.saveConversation(AiConversation.create(
                    companyId, userId, "/assistente", null, "Relatório do dia — " + today.format(DAY_FORMAT)));
            TenantContext.setCompanyId(companyId);
            chatRepository.saveMessage(AiMessage.create(companyId, conversation.getId(), "user",
                    "Gere o relatório do dia da operação."));
            TenantContext.setCompanyId(companyId);
            chatRepository.saveMessage(AiMessage.create(companyId, conversation.getId(), "assistant", report));
            TenantContext.setCompanyId(companyId);
            conversation.touch();
            chatRepository.saveConversation(conversation);

            return new AiDailyReportResponse(conversation.getId(), report, aiProvider.providerName(),
                    Instant.now());
        } finally {
            TenantContext.clear();
        }
    }

    private String generateText(UUID companyId, UUID userId, AiQueueMetrics current) {
        List<AiProvider.ChatMessage> messages = List.of(
                new AiProvider.ChatMessage("system", systemPrompt()),
                new AiProvider.ChatMessage("user", userPrompt(current)));
        try {
            String content = aiProvider.chat(new AiProvider.ChatRequest(
                    companyId, userId, messages, List.of())
                    .withUsage(AiUsageSource.ASSISTANT, FEATURE, null));
            if (content != null && !content.isBlank()) {
                return content.trim();
            }
        } catch (RuntimeException e) {
            log.warn("Falha ao gerar relatório do dia com IA (company={}, userId={}): {}",
                    companyId, userId, e.getMessage());
        }
        return fallback(current);
    }

    private String systemPrompt() {
        return "Você é o Léo, assistente de inteligência comercial de um CRM de atendimento. "
                + "Gere um relatório diário curto, objetivo e acionável para o gestor, em português do Brasil. "
                + "Use APENAS os números fornecidos; nunca invente dados. Estruture com um título "
                + "\"Relatório do dia\", 2 a 4 bullets com os números da operação e uma seção "
                + "\"O que fazer agora\" com recomendações práticas. Texto simples, sem tabelas e sem emojis.";
    }

    private String userPrompt(AiQueueMetrics current) {
        StringBuilder sb = new StringBuilder("Dados da operação:\n");
        sb.append("- Clientes aguardando resposta agora: ").append(current.waitingCount()).append('\n');
        if (current.waitingCount() > 0 && current.oldestWaitingSince() != null) {
            long wait = Math.max(0, java.time.Duration.between(
                    current.oldestWaitingSince(), LocalDateTime.now(ZONE)).toMinutes());
            sb.append("- Espera mais antiga: ").append(AiInsightService.humanizeMinutes(wait)).append('\n');
        }
        Double median = current.medianFirstResponseMinutes();
        if (median != null) {
            sb.append("- Mediana até a 1ª resposta (últimos ").append(SLA_WINDOW_DAYS).append(" dias): ")
                    .append(AiInsightService.humanizeMinutes(Math.round(median))).append('\n');
        } else {
            sb.append("- Ainda não há dados de primeira resposta nos últimos ")
                    .append(SLA_WINDOW_DAYS).append(" dias.\n");
        }
        sb.append("\nGere o relatório do dia.");
        return sb.toString();
    }

    private String fallback(AiQueueMetrics current) {
        StringBuilder sb = new StringBuilder("Relatório do dia\n");
        sb.append("- Clientes aguardando resposta: ").append(current.waitingCount()).append('\n');
        if (current.waitingCount() > 0 && current.oldestWaitingSince() != null) {
            long wait = Math.max(0, java.time.Duration.between(
                    current.oldestWaitingSince(), LocalDateTime.now(ZONE)).toMinutes());
            sb.append("- Espera mais antiga: ").append(AiInsightService.humanizeMinutes(wait)).append('\n');
        }
        Double median = current.medianFirstResponseMinutes();
        sb.append("- Mediana até a 1ª resposta (últimos ").append(SLA_WINDOW_DAYS).append(" dias): ")
                .append(median == null ? "sem dados"
                        : AiInsightService.humanizeMinutes(Math.round(median)))
                .append('\n');
        sb.append("\nO que fazer agora\n");
        if (current.waitingCount() > 0) {
            sb.append("- Priorize responder os clientes que estão esperando há mais tempo.\n");
        } else {
            sb.append("- A fila está em dia; aproveite para revisar as conversas do dia.\n");
        }
        return sb.toString();
    }
}
