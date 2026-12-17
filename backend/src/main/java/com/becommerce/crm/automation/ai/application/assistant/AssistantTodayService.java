package com.becommerce.crm.automation.ai.application.assistant;

import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.Card;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.Change;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.SetupStep;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.Today;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.Setup;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.StageDeals;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.Waiting;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.DismissKind;
import com.becommerce.crm.automation.ai.application.service.AiInsightService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Abas Hoje e Para crescer: sinais da conta menos o que a pessoa já escondeu. Só SQL, sem crédito de IA. */
@Service
public class AssistantTodayService {

    static final String QUEUE = "WAITING_QUEUE";
    static final String STALE = "STALE_DEALS";
    static final String TEACH = "GROW_TEACH_AGENT";
    static final String QUIET = "GROW_QUIET_CUSTOMERS";

    private static final int MEDIAN_DAYS = 30;
    private static final int CHANGE_DAYS = 7;
    private static final int SNOOZE_HOURS = 24;
    private static final int QUIET_DAYS = 90;
    private static final int MIN_QUIET = 10;
    private static final int MIN_QUESTIONS = 3;
    private static final int MAX_QUESTIONS = 200;

    private final AssistantMetricsRepository metrics;
    private final AssistantStoreRepository store;
    private final Clock clock;

    @Autowired
    public AssistantTodayService(AssistantMetricsRepository metrics, AssistantStoreRepository store) {
        this(metrics, store, Clock.system(AssistantQueryService.ZONE));
    }

    AssistantTodayService(AssistantMetricsRepository metrics, AssistantStoreRepository store, Clock clock) {
        this.metrics = metrics;
        this.store = store;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Today today(AssistantAccess access) {
        return AssistantQueryService.inTenant(access.companyId(), () -> {
            LocalDateTime now = LocalDateTime.now(clock);
            Set<String> hidden = store.hiddenKeys(access.companyId(), access.userId(), now);
            List<Card> cards = new ArrayList<>();
            if (access.conversations() && !hidden.contains(QUEUE)) {
                addQueue(cards, access, now);
            }
            if (access.deals() && !hidden.contains(STALE)) {
                addStale(cards, access, now);
            }
            return new Today(now.toLocalDate(), steps(metrics.setup(access.companyId())), cards,
                    changes(access, now).stream().filter(change -> !hidden.contains(change.key())).toList());
        });
    }

    @Transactional(readOnly = true)
    public List<Card> growth(AssistantAccess access) {
        return AssistantQueryService.inTenant(access.companyId(), () -> {
            LocalDateTime now = LocalDateTime.now(clock);
            Set<String> hidden = store.hiddenKeys(access.companyId(), access.userId(), now);
            List<Card> cards = new ArrayList<>();
            if (access.manage() && !hidden.contains(TEACH)) {
                int open = metrics.openQuestions(access.companyId(), now.minusDays(MEDIAN_DAYS), now, MAX_QUESTIONS)
                        .size();
                if (open >= MIN_QUESTIONS) {
                    cards.add(new Card(TEACH, "Ensine o agente de IA",
                            open + " perguntas de clientes ficaram sem resposta nos últimos 30 dias.",
                            "Abrir Agentes de IA", "/settings/agents",
                            "Como organizo as respostas que faltam no agente de IA?"));
                }
            }
            if (access.campaigns() && access.conversations() && !hidden.contains(QUIET)) {
                long quiet = metrics.quietCustomers(access, now.minusDays(QUIET_DAYS));
                if (quiet >= MIN_QUIET) {
                    cards.add(new Card(QUIET, "Chame de volta quem parou de falar com você",
                            quiet + " clientes não conversam com a equipe há mais de 90 dias.",
                            "Abrir campanhas", "/campaigns",
                            "Que mensagem posso mandar para clientes sem contato há mais de 90 dias?"));
                }
            }
            return cards;
        });
    }

    @Transactional
    public void dismiss(AssistantAccess access, String key, DismissKind kind) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime until = switch (kind) {
            case SNOOZE -> now.plusHours(SNOOZE_HOURS);
            case DISMISS -> now.plusDays(CHANGE_DAYS);
            case MUTE -> null;
        };
        AssistantQueryService.inTenant(access.companyId(), () -> {
            store.dismiss(access.companyId(), access.userId(), key, kind, until);
            return null;
        });
    }

    private void addQueue(List<Card> cards, AssistantAccess access, LocalDateTime now) {
        Waiting waiting = metrics.waiting(access, now);
        if (waiting.count() == 0 || waiting.oldestSince() == null) {
            return;
        }
        long oldest = Math.max(0, Duration.between(waiting.oldestSince(), now).toMinutes());
        Double median = metrics.medianFirstResponse(access, now.minusDays(MEDIAN_DAYS), now);
        String comparison = median == null
                ? " Ainda não há respostas suficientes para comparar com os últimos 30 dias."
                : " A mediana dos últimos 30 dias é de " + AiInsightService.humanizeMinutes(Math.round(median))
                        + (oldest > median ? ": esta espera está acima do normal." : ": está dentro do normal.");
        cards.add(new Card(QUEUE,
                waiting.count() == 1 ? "1 cliente esperando resposta"
                        : waiting.count() + " clientes esperando resposta",
                "A espera mais antiga é de " + AiInsightService.humanizeMinutes(oldest) + "." + comparison,
                "Abrir a conversa", "/inbox?conversation=" + waiting.oldestConversationId(),
                "Quais clientes estão esperando resposta há mais tempo?"));
    }

    private void addStale(List<Card> cards, AssistantAccess access, LocalDateTime now) {
        long stale = metrics.dealsByStage(access.companyId(), now).stream().mapToLong(StageDeals::stale).sum();
        if (stale == 0) {
            return;
        }
        cards.add(new Card(STALE, stale == 1 ? "1 negócio parado" : stale + " negócios parados",
                "Na mesma etapa além do prazo do funil (" + AssistantMetricsRepository.DEFAULT_STALE_DAYS
                        + " dias quando o funil não define um).",
                "Ver os negócios parados", "/pipeline", "Quais negócios estão parados no pipeline?"));
    }

    private List<Change> changes(AssistantAccess access, LocalDateTime now) {
        LocalDateTime from = now.minusDays(CHANGE_DAYS);
        LocalDateTime before = from.minusDays(CHANGE_DAYS);
        List<Change> list = new ArrayList<>();
        if (access.conversations()) {
            add(list, "CHANGE_TICKETS", "Atendimentos", true, true,
                    metrics.ticketsOpened(access, from, now), metrics.ticketsOpened(access, before, from));
            add(list, "CHANGE_ANSWERED", "Clientes respondidos", true, true,
                    metrics.answeredCustomers(access, from, now), metrics.answeredCustomers(access, before, from));
            Double current = metrics.medianFirstResponse(access, from, now);
            Double previous = metrics.medianFirstResponse(access, before, from);
            if (current != null && previous != null) {
                add(list, "CHANGE_RESPONSE_TIME", "Tempo até a primeira resposta", false, false, current, previous);
            }
        }
        if (access.deals()) {
            add(list, "CHANGE_DEALS_CREATED", "Negócios novos", true, true,
                    metrics.dealsCreated(access.companyId(), from, now),
                    metrics.dealsCreated(access.companyId(), before, from));
            add(list, "CHANGE_DEALS_WON", "Negócios ganhos", true, true,
                    metrics.dealsWon(access.companyId(), from, now),
                    metrics.dealsWon(access.companyId(), before, from));
        }
        if (access.tasks()) {
            add(list, "CHANGE_TASKS", "Tarefas concluídas", true, true,
                    metrics.tasksCompleted(access.companyId(), from, now),
                    metrics.tasksCompleted(access.companyId(), before, from));
        }
        return list;
    }

    /** Sem período anterior ou sem variação, não há o que contar. */
    private static void add(List<Change> list, String key, String subject, boolean plural, boolean moreIsBetter,
                            double current, double previous) {
        Integer percent = percent(current, previous);
        if (percent == null || percent == 0) {
            return;
        }
        boolean up = percent > 0;
        String verb = up ? (plural ? "subiram" : "subiu") : (plural ? "caíram" : "caiu");
        list.add(new Change(key, subject + " " + verb + " " + Math.abs(percent) + "%", percent, up == moreIsBetter));
    }

    static Integer percent(double current, double previous) {
        return previous <= 0 ? null : Integer.valueOf((int) Math.round((current - previous) * 100 / previous));
    }

    private static List<SetupStep> steps(Setup setup) {
        return List.of(
                new SetupStep("WHATSAPP", "Conectar o seu WhatsApp", "/connections/channels", setup.whatsapp()),
                new SetupStep("TEAM", "Convidar a sua equipe", "/members", setup.team()),
                new SetupStep("CONTACTS", "Cadastrar os seus contatos", "/contacts", setup.contacts()),
                new SetupStep("DEALS", "Criar o primeiro negócio", "/pipeline", setup.deals()),
                new SetupStep("AGENT", "Ligar o agente de IA", "/settings/agents", setup.agent()));
    }
}
