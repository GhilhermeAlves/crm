package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AiCredentialControllerTest {

    private static CurrentUser user(String role) {
        return CurrentUser.fromKeycloak(UUID.randomUUID(), "a@b.c", UUID.randomUUID(),
                List.of(role), List.of("ai:agent-config"), "sub", "Nome");
    }

    @Test
    void soOSuperAdminLiberaAChaveDaPlataforma() {
        assertThat(AiCredentialController.isOwner(user(CurrentUser.PLATFORM_ADMIN_ROLE))).isTrue();
        // CRM_ADMIN é o admin de cada empresa cliente: não pode usar a chave do dono.
        assertThat(AiCredentialController.isOwner(user("CRM_ADMIN"))).isFalse();
        assertThat(AiCredentialController.isOwner(null)).isFalse();
    }
}
