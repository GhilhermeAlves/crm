package com.becommerce.crm.automation.ai.application.assistant;

import com.becommerce.crm.automation.ai.application.tool.AiToolContext;
import com.becommerce.crm.shared.security.filter.CurrentUser;

import java.util.UUID;
import java.util.function.Predicate;

/**
 * O que a pessoa pode ver no Assistente da conta. Vem sempre do usuário autenticado; CRM_ADMIN e
 * SUPER_ADMIN veem tudo.
 *
 * @param allConversations sem ela, só as próprias conversas e as sem responsável (regra do Inbox)
 */
public record AssistantAccess(UUID companyId, UUID userId, boolean tasks, boolean conversations,
                              boolean allConversations, boolean deals, boolean campaigns, boolean manage) {

    public static AssistantAccess of(CurrentUser user) {
        boolean admin = user.roles().contains("CRM_ADMIN") || user.roles().contains("SUPER_ADMIN");
        return of(user.companyId(), user.userId(), p -> admin || user.permissions().contains(p));
    }

    public static AssistantAccess of(AiToolContext context) {
        return of(context.companyId(), context.userId(), context.permissions()::has);
    }

    private static AssistantAccess of(UUID companyId, UUID userId, Predicate<String> can) {
        return new AssistantAccess(companyId, userId, can.test("task:read"), can.test("omnichannel:read"),
                can.test("omnichannel:update"), can.test("opportunity:read"), can.test("campaign:create"),
                can.test("ai:agent-config"));
    }
}
