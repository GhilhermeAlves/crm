package com.becommerce.crm.shared.security.crypto;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Cifra segredos das empresas (tokens de canais, chaves de API de terceiros) com
 * AES-256-GCM. O texto cifrado sai como {@code v1:<base64(iv || dados)>}.
 *
 * <p>A chave vem de {@code app.security.secret-key} ({@code TENANT_SECRET_KEY},
 * com fallback para {@code AI_CREDENTIALS_KEY}). Em produção, sem chave o sistema
 * não sobe. Fora de produção usa uma chave fixa de desenvolvimento.
 *
 * <p>Valores sem o prefixo {@code v1:} vêm do formato antigo do {@code AiKeyCipher}
 * e são lidos com as chaves legadas (a configurada e a derivada da senha do banco).
 */
@Component
public class TenantSecretCipher {

    public static final String PREFIX = "v1:";

    private static final Logger log = LoggerFactory.getLogger(TenantSecretCipher.class);
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final String DEV_SECRET = "crm-dev-tenant-secret-key-nao-usar-em-producao";

    private final SecretKeySpec key;
    private final List<SecretKeySpec> legacyKeys;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    public TenantSecretCipher(@Value("${app.security.secret-key:${app.ai.credentials-key:}}") String configuredKey,
                              @Value("${app.ai.credentials-key:}") String legacyAiKey,
                              @Value("${spring.datasource.password:}") String datasourcePassword,
                              Environment environment) {
        this(configuredKey, legacyAiKey, datasourcePassword,
                environment.acceptsProfiles(Profiles.of("prod")));
    }

    public TenantSecretCipher(String configuredKey, String legacyAiKey, String datasourcePassword,
                              boolean production) {
        if (isBlank(configuredKey)) {
            if (production) {
                throw new IllegalStateException(
                        "TENANT_SECRET_KEY não configurada: defina a chave mestra antes de subir em produção");
            }
            log.warn("TENANT_SECRET_KEY não configurada; usando chave de desenvolvimento");
            configuredKey = DEV_SECRET;
        }
        this.key = deriveKey(configuredKey);
        List<SecretKeySpec> legacy = new ArrayList<>();
        if (!isBlank(legacyAiKey)) {
            legacy.add(deriveKey(legacyAiKey));
        }
        legacy.add(deriveKey("crm-ai-credentials:" + (datasourcePassword == null ? "" : datasourcePassword)));
        this.legacyKeys = List.copyOf(legacy);
    }

    /** Cifra no formato atual ({@code v1:}). */
    public String encrypt(String plain) {
        if (plain == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            return PREFIX + Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar o segredo", e);
        }
    }

    /** Decifra o formato atual e, sem prefixo, o formato antigo. */
    public String decrypt(String stored) {
        if (stored == null) {
            return null;
        }
        if (stored.startsWith(PREFIX)) {
            try {
                return decryptWith(key, stored.substring(PREFIX.length()));
            } catch (GeneralSecurityException | IllegalArgumentException e) {
                throw new SecretUnreadableException(e);
            }
        }
        for (SecretKeySpec legacyKey : legacyKeys) {
            try {
                return decryptWith(legacyKey, stored);
            } catch (GeneralSecurityException | IllegalArgumentException ignored) {
                // tenta a próxima chave legada
            }
        }
        throw new SecretUnreadableException(null);
    }

    /** O valor está no formato atual (não precisa ser cifrado de novo). */
    public static boolean isCurrentFormat(String stored) {
        return stored != null && stored.startsWith(PREFIX);
    }

    private static String decryptWith(SecretKeySpec k, String base64) throws GeneralSecurityException {
        byte[] data = Base64.getDecoder().decode(base64);
        if (data.length <= IV_BYTES) {
            throw new GeneralSecurityException("Texto cifrado curto demais");
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES));
        return new String(cipher.doFinal(data, IV_BYTES, data.length - IV_BYTES), StandardCharsets.UTF_8);
    }

    private static SecretKeySpec deriveKey(String secret) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(digest, "AES");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /** O segredo não pôde ser decifrado (chave mestra trocada ou dado corrompido). */
    public static class SecretUnreadableException extends IllegalStateException {
        public SecretUnreadableException(Throwable cause) {
            super("Segredo não pôde ser lido; cadastre-o novamente", cause);
        }
    }
}
