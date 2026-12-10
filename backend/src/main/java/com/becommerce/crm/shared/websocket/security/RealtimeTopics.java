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

    static boolean canSubscribe(CurrentUser user, String destination) {
        if (OWN_NOTIFICATIONS.equals(destination)) {
            return true;
        }
        // Comparação exata: o broker aceita curingas ("/topic/**") no destino.
        return user.companyId() != null && inbox(user.companyId()).equals(destination)
                && (user.permissions().contains("omnichannel:read")
                || user.roles().contains("CRM_ADMIN") || user.isPlatformAdmin());
    }
}
