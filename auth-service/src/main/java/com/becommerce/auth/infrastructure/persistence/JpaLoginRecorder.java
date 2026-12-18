package com.becommerce.auth.infrastructure.persistence;

import com.becommerce.auth.application.identity.port.output.LoginRecorder;
import com.becommerce.auth.infrastructure.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Atualiza {@code users.last_login_at}. A conexão é aberta com
 * {@code app.current_identity_email} = e-mail do próprio usuário, o que libera a
 * leitura e o UPDATE da própria linha pelo RLS (identity_email_*_policy).
 */
@Component
public class JpaLoginRecorder implements LoginRecorder {

    private static final Logger log = LoggerFactory.getLogger(JpaLoginRecorder.class);

    private final SpringDataUserRepository springData;

    public JpaLoginRecorder(SpringDataUserRepository springData) {
        this.springData = springData;
    }

    @Override
    public void recordLogin(UUID userId, String email) {
        if (userId == null || email == null || email.isBlank()) {
            return;
        }
        UUID previousCompany = TenantContext.getCompanyId();
        String previousSub = TenantContext.getKeycloakSub();
        String previousEmail = TenantContext.getIdentityEmail();
        TenantContext.setCompanyId(null);
        TenantContext.setKeycloakSub(null);
        TenantContext.setIdentityEmail(email);
        try {
            if (springData.touchLastLogin(userId) == 0) {
                log.warn("Último acesso não gravado (linha não encontrada pelo RLS): user={}", userId);
            }
        } catch (RuntimeException e) {
            log.warn("Falha ao gravar o último acesso: user={} erro={}", userId, e.getMessage());
        } finally {
            TenantContext.setCompanyId(previousCompany);
            TenantContext.setKeycloakSub(previousSub);
            TenantContext.setIdentityEmail(previousEmail);
        }
    }
}
