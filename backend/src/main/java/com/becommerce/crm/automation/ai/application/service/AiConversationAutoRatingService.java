package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiConversationRatingRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AiConversationRating;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.domain.ConversationResolvedEvent;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Nota automática ao encerrar: quando um atendimento é resolvido e a governança
 * da empresa tem a nota ligada, a IA avalia o atendimento em quatro critérios
 * (clareza, assertividade, objetividade e utilidade, de 1 a 5) e grava em
 * {@code ai_conversation_ratings}. Roda depois do commit e fora da requisição:
 * qualquer falha (orçamento, provider, conversa vazia) só é logada.
 */
@Service
public class AiConversationAutoRatingService {

    private static final Logger log = LoggerFactory.getLogger(AiConversationAutoRatingService.class);

    static final String FEATURE = "copilot.conversation_rating";
    static final int HISTORY_LIMIT = 60;
    static final int MIN_MESSAGES = 2;

    static final String SYSTEM_PROMPT = """
            Você avalia a qualidade de um atendimento ao cliente já encerrado, em português do Brasil.
            Dê uma nota inteira de 1 a 5 para cada critério, olhando só as mensagens do atendimento:
            clareza (respostas fáceis de entender), assertividade (resolveu o que o cliente pediu), \
            objetividade (sem rodeios nem repetição) e utilidade (o cliente saiu com o próximo passo claro).
            Responda EXATAMENTE neste formato, sem nada antes:
            clareza: N
            assertividade: N
            objetividade: N
            utilidade: N
            resumo: uma frase curta justificando as notas""";

    private static final Pattern SCORE = Pattern.compile(
            "(?im)^\\s*(clareza|assertividade|objetividade|utilidade)\\s*:\\s*([1-5])");
    private static final Pattern SUMMARY = Pattern.compile("(?im)^\\s*resumo\\s*:\\s*(.+)$");
    private static final int SUMMARY_MAX = 1000;

    private final OmnichannelMessageRepository messages;
    private final AiConversationRatingRepository ratings;
    private final AiGovernanceService governance;
    private final AiChatFailover ai;

    public AiConversationAutoRatingService(OmnichannelMessageRepository messages,
                                           AiConversationRatingRepository ratings,
                                           AiGovernanceService governance,
                                           AiChatFailover ai) {
        this.messages = messages;
        this.ratings = ratings;
        this.governance = governance;
        this.ai = ai;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onResolved(ConversationResolvedEvent event) {
        try {
            rate(event.companyId(), event.conversationId());
        } catch (RuntimeException e) {
            log.warn("Nota automática ao encerrar falhou (company={}, conversation={}): {}",
                    event.companyId(), event.conversationId(), e.getMessage());
        }
    }

    /** Avalia e grava; devolve vazio quando desligado, já avaliado ou sem conversa suficiente. */
    public Optional<AiConversationRating> rate(UUID companyId, UUID conversationId) {
        List<String> lines;
        try {
            TenantContext.setCompanyId(companyId);
            if (!governance.isRatingEnabled(companyId)
                    || ratings.findByConversation(companyId, conversationId).isPresent()) {
                return Optional.empty();
            }
            lines = messages.findRecentByConversation(conversationId, HISTORY_LIMIT).stream()
                    .filter(m -> m.getBody() != null && !m.getBody().isBlank())
                    .map(ConversationSummaryService::line)
                    .toList();
        } finally {
            TenantContext.clear();
        }
        if (lines.size() < MIN_MESSAGES) {
            return Optional.empty();
        }
        AiProvider.ChatResult result = ai.chat(new AiProvider.ChatRequest(companyId, null, List.of(
                new AiProvider.ChatMessage("system", SYSTEM_PROMPT),
                new AiProvider.ChatMessage("user", String.join("\n", lines))),
                List.of(), new AiProvider.GenerationParams(null, 0.0, 200, null))
                .withUsage(AiUsageSource.COPILOT, FEATURE, conversationId.toString()));
        Optional<Scores> scores = parse(result.content());
        if (scores.isEmpty()) {
            log.warn("Nota automática: resposta fora do formato (conversation={}).", conversationId);
            return Optional.empty();
        }
        Scores s = scores.get();
        try {
            TenantContext.setCompanyId(companyId);
            return Optional.of(ratings.save(new AiConversationRating(UUID.randomUUID(), companyId,
                    conversationId, null, s.clarity(), s.assertiveness(), s.objectivity(), s.helpfulness(),
                    s.summary(), Instant.now())));
        } finally {
            TenantContext.clear();
        }
    }

    record Scores(int clarity, int assertiveness, int objectivity, int helpfulness, String summary) {
    }

    /** Lê as 4 notas (todas obrigatórias) e o resumo opcional. */
    static Optional<Scores> parse(String content) {
        if (content == null || content.isBlank()) {
            return Optional.empty();
        }
        Integer clarity = null;
        Integer assertiveness = null;
        Integer objectivity = null;
        Integer helpfulness = null;
        Matcher m = SCORE.matcher(content);
        while (m.find()) {
            int value = Integer.parseInt(m.group(2));
            switch (m.group(1).toLowerCase()) {
                case "clareza" -> clarity = value;
                case "assertividade" -> assertiveness = value;
                case "objetividade" -> objectivity = value;
                default -> helpfulness = value;
            }
        }
        if (clarity == null || assertiveness == null || objectivity == null || helpfulness == null) {
            return Optional.empty();
        }
        Matcher sm = SUMMARY.matcher(content);
        String summary = sm.find() ? sm.group(1).strip() : null;
        if (summary != null && summary.length() > SUMMARY_MAX) {
            summary = summary.substring(0, SUMMARY_MAX);
        }
        return Optional.of(new Scores(clarity, assertiveness, objectivity, helpfulness, summary));
    }
}
