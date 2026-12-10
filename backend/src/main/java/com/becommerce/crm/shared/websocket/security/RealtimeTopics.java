package com.becommerce.crm.shared.websocket.security;

import com.becommerce.crm.shared.security.filter.CurrentUser;

import java.util.UUID;

/** Tópicos existentes e quem pode assinar cada um. O que não está aqui é recusado. */
public final class RealtimeTopics {

    static final String OWN_NOTIFICATIONS = "/user/queue/notifications";

    private RealtimeTopics() {
    }

    /** Avisos da caixa de entrada da empresa (só ids; os dados vêm pela API). */
    public static String inbox(UUID companyId) {
        return "/topic/companies/" + companyId + "/inbox";
    }

    /** Avisos do chat interno de uma pessoa: só ela pode assinar. */
    public static String teamChat(UUID companyId, UUID userId) {
        return "/topic/companies/" + companyId + "/users/" + userId + "/team-chat";
    }

    static boolean canSubscribe(CurrentUser user, String destination) {
        if (OWN_NOTIFICATIONS.equals(destination)) {
            return true;
        }
        // Comparação exata: o broker aceita curingas ("/topic/**") no destino.
        if (user.companyId() == null) {
            return false;
        }
        if (teamChat(user.companyId(), user.userId()).equals(destination)) {
            return can(user, "team-chat:use");
        }
        return inbox(user.companyId()).equals(destination) && can(user, "omnichannel:read");
    }

    private static boolean can(CurrentUser user, String permission) {
        return user.permissions().contains(permission)
                || user.roles().contains("CRM_ADMIN") || user.isPlatformAdmin();
    }
}
