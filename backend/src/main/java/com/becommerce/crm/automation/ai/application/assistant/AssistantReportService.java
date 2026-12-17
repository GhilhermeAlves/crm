package com.becommerce.crm.automation.ai.application.assistant;

import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.Compared;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.Report;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.AskedQuestion;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.QuestionFilter;
import com.becommerce.crm.automation.ai.application.service.AiFileReader;
import com.becommerce.crm.automation.ai.domain.AiConversationNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/** Aba Relatório. Todos os números vêm de SQL, sem crédito de IA. */
@Service
public class AssistantReportService {

    public enum Period { WEEK, MONTH }

    private static final int WEEK_DAYS = 7;
    private static final int QUESTION_LIMIT = 100;

    private final AssistantMetricsRepository metrics;
    private final AssistantStoreRepository store;
    private final Clock clock;

    @Autowired
    public AssistantReportService(AssistantMetricsRepository metrics, AssistantStoreRepository store) {
        this(metrics, store, Clock.system(AssistantQueryService.ZONE));
    }

    AssistantReportService(AssistantMetricsRepository metrics, AssistantStoreRepository store, Clock clock) {
        this.metrics = metrics;
        this.store = store;
        this.clock = clock;
    }

    /** Intervalo do relatório e o anterior, com o mesmo corte de horário quando o período ainda corre. */
    record Window(LocalDate firstDay, LocalDate lastDay, LocalDateTime from, LocalDateTime to,
                  LocalDateTime previousFrom, LocalDateTime previousTo) {
    }

    /** {@code back}: quantos períodos para trás; zero é o atual, até agora. */
    static Window window(Period period, int back, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        if (period == Period.WEEK) {
            LocalDate last = today.minusDays((long) WEEK_DAYS * back);
            LocalDateTime from = last.minusDays(WEEK_DAYS - 1L).atStartOfDay();
            LocalDateTime to = back == 0 ? now : last.plusDays(1).atStartOfDay();
            return new Window(from.toLocalDate(), last, from, to, from.minusDays(WEEK_DAYS), to.minusDays(WEEK_DAYS));
        }
        YearMonth month = YearMonth.from(today).minusMonths(back);
        LocalDateTime from = month.atDay(1).atStartOfDay();
        LocalDateTime to = back == 0 ? now : month.plusMonths(1).atDay(1).atStartOfDay();
        return new Window(from.toLocalDate(), back == 0 ? today : month.atEndOfMonth(), from, to,
                from.minusMonths(1), back == 0 ? now.minusMonths(1) : from);
    }

    @Transactional(readOnly = true)
    public Report report(AssistantAccess access, Period period, int back) {
        return AssistantQueryService.inTenant(access.companyId(), () -> {
            LocalDateTime now = LocalDateTime.now(clock);
            Window w = window(period, back, now);
            UUID company = access.companyId();
            boolean talks = access.conversations();
            return new Report(w.firstDay(), w.lastDay(), back == 0,
                    talks ? compare(metrics.answeredCustomers(access, w.from(), w.to()),
                            metrics.answeredCustomers(access, w.previousFrom(), w.previousTo())) : null,
                    access.deals() ? Long.valueOf(metrics.resumedDeals(company, w.from(), w.to())) : null,
                    talks ? metrics.agentActivity(access, w.from(), w.to()) : null,
                    talks ? Long.valueOf(metrics.taughtAnswers(company, w.from(), w.to())) : null,
                    metrics.confirmedActions(company, w.from(), w.to()),
                    access.deals() ? metrics.dealsByStage(company, now) : null,
                    access.allConversations() && talks
                            ? metrics.openQuestions(company, w.from(), w.to(), QUESTION_LIMIT) : null);
        });
    }

    /** Perguntas da própria pessoa ao assistente, da mais recente para a mais antiga. */
    @Transactional(readOnly = true)
    public List<AskedQuestion> questions(AssistantAccess access, QuestionFilter filter) {
        return AssistantQueryService.inTenant(access.companyId(), () -> store.questions(access.companyId(),
                access.userId(), filter, QUESTION_LIMIT).stream().map(AssistantReportService::withoutFile).toList());
    }

    @Transactional
    public void feedback(AssistantAccess access, UUID messageId, String value) {
        boolean saved = AssistantQueryService.inTenant(access.companyId(),
                () -> store.feedback(access.companyId(), access.userId(), messageId, value));
        if (!saved) {
            throw new AiConversationNotFoundException("Resposta não encontrada ou sem acesso.");
        }
    }

    private static Compared compare(long current, long previous) {
        return new Compared(current, previous, AssistantTodayService.percent(current, previous));
    }

    /** O conteúdo lido do anexo fica fora da lista; aparece só a pergunta ou o nome do arquivo. */
    static AskedQuestion withoutFile(AskedQuestion asked) {
        String text = asked.question();
        int file = text.indexOf(AiFileReader.FILE_MARK);
        if (file > 0) {
            text = text.substring(0, file).strip();
        } else if (file == 0) {
            int end = text.indexOf(']');
            text = end < 0 ? "Arquivo" : text.substring(1, end);
        }
        return new AskedQuestion(asked.id(), asked.conversationId(), text, asked.askedAt(), asked.unanswered(),
                asked.feedback());
    }
}
