package com.becommerce.crm.automation.ai.application.tool.tools;

import com.becommerce.crm.automation.ai.application.assistant.AssistantAccess;
import com.becommerce.crm.automation.ai.application.assistant.AssistantQueryService;
import com.becommerce.crm.automation.ai.application.tool.AbstractAiReadTool;
import com.becommerce.crm.automation.ai.application.tool.AiToolContext;
import com.becommerce.crm.automation.ai.application.tool.AiToolResult;
import org.springframework.stereotype.Component;

import java.util.Map;

/** {@code list_open_tasks}: Lista as tarefas abertas uma por uma: responsável, cliente, data de criação e dias de atraso. */
@Component
public class OpenTasksTool extends AbstractAiReadTool {

    private static final String NAME = "list_open_tasks";

    private final AssistantQueryService queries;

    public OpenTasksTool(AssistantQueryService queries) {
        super(NAME, "Lista as tarefas abertas uma por uma: responsável, cliente, data de criação e dias de atraso.",
                "task:read", Map.of("only_overdue", stringProp("true para trazer só as atrasadas")));
        this.queries = queries;
    }

    @Override
    protected AiToolResult doExecute(AiToolContext ctx, Map<String, Object> arguments) {
        return AiToolResult.ok(NAME, queries.openTasks(AssistantAccess.of(ctx),
                "true".equalsIgnoreCase(string(arguments, "only_overdue"))));
    }
}
