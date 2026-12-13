package com.becommerce.crm.automation.ai.application.port.output;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Chave da OpenAI por empresa (tabela company_ai_credentials, sob RLS). */
public interface AiCredentialRepository {

    Optional<StoredCredential> find(UUID companyId);

    void saveKey(UUID companyId, String encryptedKey, String last4, UUID userId);

    void removeKey(UUID companyId, UUID userId);

    void setPlatformKeyAllowed(UUID companyId, boolean allowed, UUID userId);

    record StoredCredential(String encryptedKey, String last4, Instant validatedAt,
                            boolean platformKeyAllowed, Instant updatedAt) {
        public boolean hasOwnKey() {
            return encryptedKey != null && !encryptedKey.isBlank();
        }
    }
}
