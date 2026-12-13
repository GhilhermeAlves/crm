package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.service.AiChatFailover;
import com.becommerce.crm.automation.ai.domain.AiProviderException;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.StageRepository;
import com.becommerce.crm.sales.pipeline.domain.Pipeline;
import com.becommerce.crm.sales.pipeline.domain.Stage;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineNotFoundException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * "Pedir à IA" e "Refazer com IA" da Central de vendas: sugere perguntas e passos de uma etapa.
 * Só roda quando a pessoa clica, e nada é gravado aqui: a sugestão volta para o editor, que salva.
 */
@Service
public class PlaybookAiService {

    public record DraftRequest(UUID stageId, String instruction, List<String> current) {}

    public record Draft(List<String> questions, List<String> steps) {}

    static final String SYSTEM_PROMPT = """
            Você ajuda uma equipe comercial brasileira a escrever o roteiro de vendas de uma etapa do funil.
            Responda só com linhas neste formato, sem mais nada:
            P: <pergunta que o vendedor faz ao cliente nesta etapa>
            S: <passo que o vendedor cumpre antes de mover o negócio para a próxima etapa>
            Escreva de 3 a 5 perguntas e de 2 a 4 passos, curtos, em português do Brasil.
            Não invente preços, prazos ou promessas.""";

    private static final int MAX_ITEM = 1000;

    private final PipelineRepository pipelines;
    private final StageRepository stages;
    private final AiChatFailover ai;

    public PlaybookAiService(PipelineRepository pipelines, StageRepository stages, AiChatFailover ai) {
        this.pipelines = pipelines;
        this.stages = stages;
        this.ai = ai;
    }

    public Draft draft(UUID companyId, UUID userId, UUID pipelineId, DraftRequest request) {
        Pipeline pipeline;
        List<Stage> ordered;
        try {
            TenantContext.setCompanyId(companyId);
            pipeline = pipelines.findById(pipelineId).filter(p -> p.getCompanyId().equals(companyId))
                    .orElseThrow(() -> new PipelineNotFoundException(pipelineId));
            ordered = stages.findByPipelineIdOrdered(pipelineId);
        } finally {
            TenantContext.clear();
        }
        Stage stage = ordered.stream().filter(s -> s.getId().equals(request.stageId())).findFirst()
                .orElseThrow(() -> new PipelineNotFoundException(pipelineId));

        StringBuilder prompt = new StringBuilder()
                .append("Funil: ").append(pipeline.getName())
                .append("\nEtapas: ").append(String.join(" → ", ordered.stream().map(Stage::getName).toList()))
                .append("\nEtapa a escrever: ").append(stage.getName());
        if (request.current() != null && !request.current().isEmpty()) {
            prompt.append("\nO que já está escrito nesta etapa:\n- ")
                    .append(String.join("\n- ", request.current().stream().limit(20).toList()));
        }
        if (request.instruction() != null && !request.instruction().isBlank()) {
            prompt.append("\nPedido da equipe: ").append(cut(request.instruction().strip(), 500));
        }

        AiProvider.ChatResult result = ai.chat(new AiProvider.ChatRequest(companyId, userId, List.of(
                new AiProvider.ChatMessage("system", SYSTEM_PROMPT),
                new AiProvider.ChatMessage("user", prompt.toString())),
                List.of(), new AiProvider.GenerationParams(null, 0.4, 500, null))
                .withUsage(AiUsageSource.COPILOT, "copilot.pipeline_playbook_draft",
                        request.stageId() != null ? request.stageId().toString() : null));
        Draft draft = parse(result.content());
        if (draft.questions().isEmpty() && draft.steps().isEmpty()) {
            throw new AiProviderException("A IA não devolveu sugestões. Tente de novo.");
        }
        return draft;
    }

    static Draft parse(String content) {
        List<String> questions = new ArrayList<>();
        List<String> steps = new ArrayList<>();
        if (content != null) {
            for (String raw : content.split("\\R")) {
                String line = raw.strip().replaceFirst("^[-*•]\\s*", "");
                if (line.length() < 3 || line.charAt(1) != ':') {
                    continue;
                }
                String text = cut(line.substring(2).strip(), MAX_ITEM);
                if (text.isEmpty()) {
                    continue;
                }
                switch (Character.toUpperCase(line.charAt(0))) {
                    case 'P' -> questions.add(text);
                    case 'S' -> steps.add(text);
                    default -> { }
                }
            }
        }
        return new Draft(questions, steps);
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
