package com.becommerce.crm.shared.security.crypto;

import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TenantSecretCipherTest {

    @Test
    void encryptAndDecrypt_roundTripWithPrefix() {
        TenantSecretCipher cipher = new TenantSecretCipher("chave-mestra", "", "db", true);
        String stored = cipher.encrypt("EAAG-token");
        assertThat(stored).startsWith("v1:").doesNotContain("EAAG");
        assertThat(TenantSecretCipher.isCurrentFormat(stored)).isTrue();
        assertThat(cipher.decrypt(stored)).isEqualTo("EAAG-token");
    }

    @Test
    void sameValue_producesDifferentCiphertexts() {
        TenantSecretCipher cipher = new TenantSecretCipher("chave-mestra", "", "db", false);
        assertThat(cipher.encrypt("x")).isNotEqualTo(cipher.encrypt("x"));
    }

    @Test
    void production_withoutMasterKey_failsOnStartup() {
        assertThatThrownBy(() -> new TenantSecretCipher("", "", "db", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TENANT_SECRET_KEY");
    }

    @Test
    void development_withoutMasterKey_usesDevKey() {
        TenantSecretCipher cipher = new TenantSecretCipher(null, null, "db", false);
        assertThat(cipher.decrypt(cipher.encrypt("ok"))).isEqualTo("ok");
    }

    @Test
    void legacyValue_derivedFromDatasourcePassword_isStillReadable() throws Exception {
        String legacy = legacyEncrypt("crm-ai-credentials:senha-do-banco", "sk-antiga");
        TenantSecretCipher cipher = new TenantSecretCipher("nova-chave", "", "senha-do-banco", true);
        assertThat(TenantSecretCipher.isCurrentFormat(legacy)).isFalse();
        assertThat(cipher.decrypt(legacy)).isEqualTo("sk-antiga");
    }

    @Test
    void legacyValue_fromAiCredentialsKey_isStillReadable() throws Exception {
        String legacy = legacyEncrypt("chave-ia", "sk-antiga");
        TenantSecretCipher cipher = new TenantSecretCipher("chave-ia", "chave-ia", "db", true);
        assertThat(cipher.decrypt(legacy)).isEqualTo("sk-antiga");
    }

    @Test
    void wrongMasterKey_throwsUnreadable() {
        String stored = new TenantSecretCipher("a", "", "db", true).encrypt("segredo");
        TenantSecretCipher other = new TenantSecretCipher("b", "", "db", true);
        assertThatThrownBy(() -> other.decrypt(stored))
                .isInstanceOf(TenantSecretCipher.SecretUnreadableException.class);
    }

    /** Formato antigo do AiKeyCipher: base64(iv || dados), chave = SHA-256 do segredo. */
    private static String legacyEncrypt(String secret, String plain) throws Exception {
        byte[] key = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
        byte[] iv = new byte[12];
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        byte[] enc = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(ByteBuffer.allocate(12 + enc.length).put(iv).put(enc).array());
    }
}
