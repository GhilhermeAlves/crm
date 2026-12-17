package com.becommerce.crm.automation.ai.application.tool.tools;

import com.becommerce.crm.automation.ai.application.assistant.AssistantAccess;
import com.becommerce.crm.automation.ai.application.assistant.AssistantQueryService;
import com.becommerce.crm.automation.ai.application.tool.AbstractAiReadTool;
import com.becommerce.crm.automation.ai.application.tool.AiToolContext;
import com.becommerce.crm.automation.ai.application.tool.AiToolResult;
import org.springframework.stereotype.Component;

import java.util.Map;

/** {@code list_stale_deals}: Negócios abertos parados na mesma etapa além do prazo do funil, do mais antigo para o mais novo. */
@Component
public class StaleDealsTool extends AbstractAiReadTool {

    private static final String NAME = "list_stale_deals";

    private final AssistantQueryService queries;

    public StaleDealsTool(AssistantQueryService queries) {
        super(NAME, "Negócios abertos parados na mesma etapa além do prazo do funil, do mais antigo para o mais novo.",
                "opportunity:read", Map.of());
        this.queries = queries;
    }

    @Override
    protected AiToolResult doExecute(AiToolContext ctx, Map<String, Object> arguments) {
        return AiToolResult.ok(NAME, queries.staleDeals(AssistantAccess.of(ctx)));
    }
}
