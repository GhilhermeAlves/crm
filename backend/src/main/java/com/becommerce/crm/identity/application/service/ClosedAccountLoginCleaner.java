package com.becommerce.crm.identity.application.service;

import com.becommerce.crm.identity.domain.event.AccountsClosedEvent;
import com.becommerce.crm.identity.infrastructure.client.AuthServiceClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Apaga no Keycloak o login das contas encerradas, só depois do commit: se a exclusão no banco
 * falhar, o login continua. Falha no Keycloak não desfaz a exclusão (fica no log para repetir).
 */
@Component
public class ClosedAccountLoginCleaner {

    private static final Logger log = LoggerFactory.getLogger(ClosedAccountLoginCleaner.class);

    private final AuthServiceClient authServiceClient;

    public ClosedAccountLoginCleaner(AuthServiceClient authServiceClient) {
        this.authServiceClient = authServiceClient;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onAccountsClosed(AccountsClosedEvent event) {
        for (String sub : event.keycloakSubs()) {
            try {
                authServiceClient.deleteKeycloakUser(sub);
            } catch (RuntimeException e) {
                log.warn("Conta encerrada no CRM, mas o login {} não foi apagado no Keycloak: {}", sub, e.getMessage());
            }
        }
    }
}
