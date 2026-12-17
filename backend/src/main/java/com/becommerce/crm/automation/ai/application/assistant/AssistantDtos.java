package com.becommerce.crm.automation.ai.application.assistant;

import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.AgentActivity;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.ConfirmedActions;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.OpenQuestion;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.PersonCount;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.StageDeals;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.TaskMember;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.WaitingItem;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.Consent;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.DismissKind;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.Suggestion;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Contratos das abas Hoje, Para crescer e Relatório do Assistente da conta. */
public final class AssistantDtos {

    private AssistantDtos() {
    }

    /** Cartão com ação. {@code question} é a pergunta pronta para o assistente. */
    public record Card(String key, String title, String description, String actionLabel, String actionRoute,
                       String question) {
    }

    public record Change(String key, String text, int percent, boolean improved) {
    }

    public record SetupStep(String key, String label, String route, boolean done) {
    }

    public record Today(LocalDate date, List<SetupStep> steps, List<Card> cards, List<Change> changes) {
    }

    public record DismissRequest(
            @NotNull @Pattern(regexp = "[A-Z_]{3,80}") String key,
            @NotNull DismissKind kind) {
    }

    /** Valor nulo desfaz a avaliação. */
    public record FeedbackRequest(@Pattern(regexp = "LIKE|DISLIKE") String value) {
    }

    /** Total do período e variação contra o anterior; {@code percent} nulo sem base de comparação. */
    public record Compared(long current, long previous, Integer percent) {
    }

    /** Blocos sem permissão chegam nulos e a tela não os mostra. */
    public record Report(LocalDate from, LocalDate to, boolean latest, Compared answered, Long resumedDeals,
                         AgentActivity agent, Long taughtAnswers, ConfirmedActions actions,
                         List<StageDeals> deals, List<OpenQuestion> openQuestions) {
    }

    /** {@code capped}: há mais tarefas do que o teto da contagem. */
    public record TaskSummary(long open, boolean capped, long overdue, long prioritized, List<TaskMember> team) {
    }

    public record TaskLine(String title, String assignee, String customer, LocalDate createdAt, LocalDateTime dueAt,
                           long daysLate, boolean prioritized) {
    }

    public record WaitingSummary(long total, List<PersonCount> byAssignee, List<WaitingItem> customers) {
    }

    /** Leitura de conversas antigas. {@code creditBrl} nulo = carteira sem limite configurado. */
    public record History(int conversations, int sampleDays, BigDecimal estimatedCostBrl, BigDecimal creditBrl,
                          boolean enoughCredit, List<Consent> consents, List<Suggestion> suggestions) {
    }

    public record DecisionRequest(
            @NotNull Boolean approve,
            @Size(max = 500) String question,
            @Size(max = 4000) String answer) {
    }
}
