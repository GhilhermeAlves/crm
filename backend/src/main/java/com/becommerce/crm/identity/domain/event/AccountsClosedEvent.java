package com.becommerce.crm.identity.domain.event;

import java.util.List;

/**
 * Contas encerradas (V219): o e-mail já foi liberado no CRM; falta apagar o login no Keycloak,
 * o que acontece depois do commit ({@code ClosedAccountLoginCleaner}).
 */
public record AccountsClosedEvent(List<String> keycloakSubs) {

    public AccountsClosedEvent {
        keycloakSubs = keycloakSubs == null ? List.of() : List.copyOf(keycloakSubs);
    }
}
