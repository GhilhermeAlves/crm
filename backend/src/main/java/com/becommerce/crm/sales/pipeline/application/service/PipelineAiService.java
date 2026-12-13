package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.service.AiChatFailover;
import com.becommerce.crm.automation.ai.domain.AiProviderException;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageDirection;
import com.becommerce.crm.sales.pipeline.application.dto.NextStepSuggestion;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityDetails;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineAiGuide;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineAiGuideRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineRepository;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineNotFoundException;
import com.becommerce.crm.sales.playbook.application.dto.PlaybookItem;
import com.becommerce.crm.sales.playbook.application.dto.SalesGuide;
import com.becommerce.crm.sales.playbook.application.service.PlaybookService;
import com.becommerce.crm.sales.playbook.domain.PlaybookItemKind;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Léo do pipeline: a documentação de como a empresa vende e a sugestão do próximo passo de cada
 * negócio, a partir dessa documentação, do roteiro da Central de vendas, da etapa e das últimas
 * mensagens com o cliente.
 */
@Service
public class PipelineAiService {

    static final int HISTORY_LIMIT = 30;
    static final int MESSAGE_MAX_CHARS = 400;

    static final String SYSTEM_PROMPT = """
            Você é o Léo, assistente de vendas de uma empresa, e escreve em português do Brasil.
            Diga ao vendedor qual é o próximo passo para este negócio avançar. Siga a documentação do \
            pipeline e o roteiro da Central de vendas quando houver: eles dizem como a empresa vende e o \
            que fazer em cada etapa. Se o roteiro tiver perguntas da etapa, sugira a que falta fazer; \
            se tiver passos pendentes, o próximo passo é o primeiro pendente, e passo obrigatório \
            pendente impede mover o negócio. Use objeções, casos e ofertas do roteiro quando servirem. \
            Responda com no máximo 4 tópicos curtos começando com "- ": o próximo passo concreto, \
            uma sugestão de mensagem para o cliente (entre aspas, curta) quando fizer sentido, e se o \
            negócio já pode ir para a próxima etapa ou ser marcado como ganho ou perdido. \
            Use só o que está nos dados; não invente valores, datas nem promessas.""";

    private final OpportunityDetailsService details;
    private final PipelineAiGuideRepository guides;
    private final PipelineRepository pipelines;
    private final OmnichannelMessageRepository messages;
    private final AiChatFailover ai;
    private final PlaybookService playbook;

    public PipelineAiService(OpportunityDetailsService details, PipelineAiGuideRepository guides,
                             PipelineRepository pipelines, OmnichannelMessageRepository messages,
                             AiChatFailover ai, PlaybookService playbook) {
        this.playbook = playbook;
        this.details = details;
        this.guides = guides;
        this.pipelines = pipelines;
        this.messages = messages;
        this.ai = ai;
    }

    @Transactional(readOnly = true)
    public PipelineAiGuide guide(UUID companyId, UUID pipelineId) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, pipelineId);
            return guides.find(companyId, pipelineId).orElse(new PipelineAiGuide("", null));
        });
    }

    @Transactional
    public PipelineAiGuide saveGuide(UUID companyId, UUID pipelineId, String content, UUID userId) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, pipelineId);
            guides.save(companyId, pipelineId, content.strip(), userId);
            return guides.find(companyId, pipelineId).orElseThrow();
        });
    }

    /** {@code canSeeConversations}: sem ele, o Léo não lê as mensagens do cliente. */
    @Transactional(readOnly = true)
    public NextStepSuggestion nextStep(UUID companyId, UUID userId, UUID opportunityId,
                                       boolean canSeeConversations) {
        OpportunityDetails deal = details.details(companyId, opportunityId, canSeeConversations);
        String guide = inTenant(companyId, () -> guides.find(companyId, deal.opportunity().pipelineId())
                .map(PipelineAiGuide::content).orElse(""));
        String manual = manual(playbook.guide(companyId, opportunityId));
        List<String> lines = deal.conversationId() == null ? List.of() : inTenant(companyId, () ->
                messages.findRecentByConversation(deal.conversationId(), HISTORY_LIMIT).stream()
                        .filter(m -> m.getBody() != null && !m.getBody().isBlank())
                        .map(PipelineAiService::line).toList());

        AiProvider.ChatResult result = ai.chat(new AiProvider.ChatRequest(companyId, userId, List.of(
                new AiProvider.ChatMessage("system", SYSTEM_PROMPT),
                new AiProvider.ChatMessage("user", prompt(deal, guide, manual, lines))),
                List.of(), new AiProvider.GenerationParams(null, 0.3, 400, null))
                .withUsage(AiUsageSource.COPILOT, "copilot.pipeline_next_step", opportunityId.toString()));
        String text = result.content() == null ? "" : result.content().trim();
        if (text.isEmpty()) {
            throw new AiProviderException("O Léo não devolveu a sugestão. Tente de novo.");
        }
        return new NextStepSuggestion(text, !guide.isBlank() || !manual.isBlank(), lines.size());
    }

    /** O roteiro da Central de vendas para a etapa atual, em texto; vazio quando não há nada escrito. */
    static String manual(SalesGuide g) {
        if (g == null) {
            return "";
        }
        List<String> out = new ArrayList<>();
        List<String> questions = g.items().stream()
                .filter(i -> i.kind() == PlaybookItemKind.QUESTION)
                .map(i -> "- " + i.body()).toList();
        if (!questions.isEmpty()) {
            out.add("Perguntas da etapa:\n" + String.join("\n", questions));
        }
        if (!g.steps().isEmpty()) {
            out.add("Passos antes de mover o negócio:\n" + g.steps().stream()
                    .map(s -> "- [" + (s.done() ? "feito" : "pendente") + "] " + s.text()
                            + (s.required() ? " (obrigatório)" : ""))
                    .collect(Collectors.joining("\n")));
        }
        addKind(out, g, PlaybookItemKind.OBJECTION, "Objeções");
        addKind(out, g, PlaybookItemKind.CASE, "Casos de sucesso");
        addKind(out, g, PlaybookItemKind.OFFER, "Ofertas valendo hoje");
        return String.join("\n\n", out);
    }

    private static void addKind(List<String> out, SalesGuide g,
                                PlaybookItemKind kind, String label) {
        List<String> lines = g.items().stream().filter(i -> i.kind() == kind).map(PipelineAiService::item).toList();
        if (!lines.isEmpty()) {
            out.add(label + ":\n" + String.join("\n", lines));
        }
    }

    private static String item(PlaybookItem i) {
        return "- " + (i.title() != null && !i.title().isBlank() ? i.title() + ": " : "") + i.body();
    }

    static String prompt(OpportunityDetails deal, String guide, String manual, List<String> lines) {
        var o = deal.opportunity();
        List<String> parts = new ArrayList<>();
        parts.add("Documentação do pipeline:\n" + (guide.isBlank() ? "(nenhuma)" : guide));
        parts.add("Roteiro da Central de vendas (etapa atual):\n" + (manual.isBlank() ? "(nada escrito)" : manual));
        parts.add("Etapas do pipeline, em ordem: " + deal.stages().stream()
                .map(OpportunityDetails.TrailStage::name).collect(Collectors.joining(" > ")));
        parts.add("Negócio: " + o.title() + "\nValor: R$ " + o.value() + "\nEtapa atual: " + o.stageName()
                + "\nSituação: " + o.status()
                + (deal.summary() != null && deal.summary().stageEnteredAt() != null
                        ? "\nNa etapa desde: " + deal.summary().stageEnteredAt().toLocalDate() : "")
                + (o.notes() != null && !o.notes().isBlank() ? "\nObservações: " + o.notes() : ""));
        parts.add("Últimas mensagens com o cliente:\n" + (lines.isEmpty() ? "(nenhuma)" : String.join("\n", lines)));
        return String.join("\n\n", parts);
    }

    static String line(Message m) {
        String who = m.getDirection() == MessageDirection.INBOUND ? "Cliente" : "Empresa";
        String body = m.getBody().strip();
        return who + ": " + (body.length() > MESSAGE_MAX_CHARS ? body.substring(0, MESSAGE_MAX_CHARS) + "…" : body);
    }

    private void requireOwned(UUID companyId, UUID pipelineId) {
        pipelines.findById(pipelineId).filter(p -> p.getCompanyId().equals(companyId))
                .orElseThrow(() -> new PipelineNotFoundException(pipelineId));
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
