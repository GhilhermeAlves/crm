package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.shared.security.crypto.TenantSecretCipher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Cifra a chave da OpenAI de cada empresa. Delega ao {@link TenantSecretCipher}:
 * grava no formato {@code v1:} e ainda lê o formato antigo (sem prefixo), que é
 * cifrado de novo na próxima vez que a chave for salva.
 */
@Component
public class AiKeyCipher {

    private final TenantSecretCipher cipher;

    @Autowired
    public AiKeyCipher(TenantSecretCipher cipher) {
        this.cipher = cipher;
    }

    /** Para testes: chave mestra e senha do banco usadas também como chaves legadas. */
    public AiKeyCipher(String configuredKey, String datasourcePassword) {
        this(new TenantSecretCipher(configuredKey, configuredKey, datasourcePassword, false));
    }

    public String encrypt(String plain) {
        return cipher.encrypt(plain);
    }

    public String decrypt(String stored) {
        try {
            return cipher.decrypt(stored);
        } catch (TenantSecretCipher.SecretUnreadableException e) {
            throw new IllegalStateException("Chave da OpenAI não pôde ser lida; cadastre-a novamente", e);
        }
    }
}
