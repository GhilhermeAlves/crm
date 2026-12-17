package com.becommerce.crm.automation.ai.application.port.output;

import com.becommerce.crm.automation.ai.application.assistant.AssistantAccess;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Números do Assistente da conta, só com SQL (nenhuma chamada de IA). Os horários são os do
 * relógio de Brasília, como o restante do sistema grava.
 */
public interface AssistantMetricsRepository {

    /** Prazo de negócio parado quando nem a etapa nem o funil definem um. */
    int DEFAULT_STALE_DAYS = 7;

    record Waiting(long count, LocalDateTime oldestSince, UUID oldestConversationId) {
    }

    record WaitingItem(UUID conversationId, String customer, String assignee, LocalDateTime since) {
    }

    record PersonCount(String name, long total) {
    }

    record TaskMember(String name, long open, long overdue, long prioritized) {
    }

    record TaskItem(UUID id, String title, String assignee, String customer, LocalDateTime createdAt,
                    LocalDateTime dueAt, boolean prioritized) {
    }

    record StageDeals(String pipeline, String stage, long open, BigDecimal openValue, long stale,
                      BigDecimal staleValue) {
    }

    record StaleDeal(UUID id, String title, String customer, String assignee, String pipeline, String stage,
                     LocalDateTime since, BigDecimal value) {
    }

    record AgentActivity(long conversations, long resolved, long handedOff) {
    }

    record ConfirmedActions(long tasks, long scheduled, long rescheduled) {
    }

    record OpenQuestion(UUID id, String question, LocalDateTime createdAt) {
    }

    record Setup(boolean whatsapp, boolean team, boolean contacts, boolean deals, boolean agent) {
    }

    /** Relógio da empresa, usado nos prazos das tarefas; nulo quando não configurado. */
    String timezone(UUID companyId);

    Waiting waiting(AssistantAccess access, LocalDateTime now);

    List<WaitingItem> waitingList(AssistantAccess access, LocalDateTime now, int limit);

    List<PersonCount> waitingByAssignee(AssistantAccess access, LocalDateTime now);

    /** Mediana, em minutos, até a primeira resposta de uma pessoa; nulo sem dados. */
    Double medianFirstResponse(AssistantAccess access, LocalDateTime from, LocalDateTime to);

    List<TaskMember> tasksByMember(UUID companyId, LocalDateTime now);

    List<TaskItem> openTasks(UUID companyId, LocalDateTime now, boolean onlyOverdue, int limit);

    List<StageDeals> dealsByStage(UUID companyId, LocalDateTime now);

    List<StaleDeal> staleDeals(UUID companyId, LocalDateTime now, int limit);

    long answeredCustomers(AssistantAccess access, LocalDateTime from, LocalDateTime to);

    long resumedDeals(UUID companyId, LocalDateTime from, LocalDateTime to);

    AgentActivity agentActivity(AssistantAccess access, LocalDateTime from, LocalDateTime to);

    long taughtAnswers(UUID companyId, LocalDateTime from, LocalDateTime to);

    ConfirmedActions confirmedActions(UUID companyId, LocalDateTime from, LocalDateTime to);

    List<OpenQuestion> openQuestions(UUID companyId, LocalDateTime from, LocalDateTime to, int limit);

    long ticketsOpened(AssistantAccess access, LocalDateTime from, LocalDateTime to);

    long dealsCreated(UUID companyId, LocalDateTime from, LocalDateTime to);

    long dealsWon(UUID companyId, LocalDateTime from, LocalDateTime to);

    long tasksCompleted(UUID companyId, LocalDateTime from, LocalDateTime to);

    /** Clientes cuja última conversa é anterior à data. */
    long quietCustomers(AssistantAccess access, LocalDateTime before);

    Setup setup(UUID companyId);
}
