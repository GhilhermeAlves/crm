package com.becommerce.crm.identity.application.service;

import com.becommerce.crm.identity.domain.event.AccountsClosedEvent;
import com.becommerce.crm.identity.infrastructure.client.AuthServiceClient;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ClosedAccountLoginCleanerTest {

    private final AuthServiceClient client = mock(AuthServiceClient.class);
    private final ClosedAccountLoginCleaner cleaner = new ClosedAccountLoginCleaner(client);

    @Test
    void removesEveryLoginEvenWhenOneFails() {
        doThrow(new IllegalStateException("keycloak fora")).when(client).deleteKeycloakUser("kc-1");

        cleaner.onAccountsClosed(new AccountsClosedEvent(List.of("kc-1", "kc-2")));

        verify(client).deleteKeycloakUser("kc-1");
        verify(client).deleteKeycloakUser("kc-2");
    }
}
