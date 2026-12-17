package com.becommerce.crm.automation.ai.application.tool.tools;

import com.becommerce.crm.automation.ai.application.assistant.AssistantAccess;
import com.becommerce.crm.automation.ai.application.assistant.AssistantQueryService;
import com.becommerce.crm.automation.ai.application.tool.AbstractAiReadTool;
import com.becommerce.crm.automation.ai.application.tool.AiToolContext;
import com.becommerce.crm.automation.ai.application.tool.AiToolResult;
import org.springframework.stereotype.Component;

import java.util.Map;

/** {@code summarize_team_tasks}: Conta as tarefas abertas da equipe por pessoa: abertas, atrasadas e priorizadas. Use para saber quem tem mais tarefas ou mais atraso. */
@Component
public class TeamTasksTool extends AbstractAiReadTool {

    private static final String NAME = "summarize_team_tasks";

    private final AssistantQueryService queries;

    public TeamTasksTool(AssistantQueryService queries) {
        super(NAME, "Conta as tarefas abertas da equipe por pessoa: abertas, atrasadas e priorizadas. Use para saber quem tem mais tarefas ou mais atraso.",
                "task:read", Map.of());
        this.queries = queries;
    }

    @Override
    protected AiToolResult doExecute(AiToolContext ctx, Map<String, Object> arguments) {
        return AiToolResult.ok(NAME, queries.taskSummary(AssistantAccess.of(ctx)));
    }
}
