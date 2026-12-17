package com.becommerce.crm.automation.ai.application.tool.tools;

import com.becommerce.crm.automation.ai.application.assistant.AssistantAccess;
import com.becommerce.crm.automation.ai.application.assistant.AssistantQueryService;
import com.becommerce.crm.automation.ai.application.tool.AbstractAiReadTool;
import com.becommerce.crm.automation.ai.application.tool.AiToolContext;
import com.becommerce.crm.automation.ai.application.tool.AiToolResult;
import org.springframework.stereotype.Component;

import java.util.Map;

/** {@code list_waiting_customers}: Clientes esperando resposta no atendimento, da espera mais antiga para a mais nova, e o total por responsável. */
@Component
public class WaitingCustomersTool extends AbstractAiReadTool {

    private static final String NAME = "list_waiting_customers";

    private final AssistantQueryService queries;

    public WaitingCustomersTool(AssistantQueryService queries) {
        super(NAME, "Clientes esperando resposta no atendimento, da espera mais antiga para a mais nova, e o total por responsável.",
                "omnichannel:read", Map.of());
        this.queries = queries;
    }

    @Override
    protected AiToolResult doExecute(AiToolContext ctx, Map<String, Object> arguments) {
        return AiToolResult.ok(NAME, queries.waiting(AssistantAccess.of(ctx)));
    }
}
