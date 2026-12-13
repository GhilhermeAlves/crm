package com.becommerce.crm.communication.omnichannel.infrastructure;

import com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException;
import com.becommerce.crm.shared.security.crypto.TenantSecretCipher;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChannelCredentialResolverTest {

    private final TenantSecretCipher cipher = new TenantSecretCipher("k", "", "db", false);
    private final Map<String, String> env = Map.of("CANAL_TOKEN", "token-env", "GLOBAL", "token-global");
    private final ChannelCredentialResolver resolver = new ChannelCredentialResolver(cipher, env::get);

    @Test
    void encryptedCredential_hasPriority() {
        String ref = "enc:" + cipher.encrypt("token-cifrado");
        assertThat(resolver.resolve(ref, "GLOBAL", "Meta")).isEqualTo("token-cifrado");
    }

    @Test
    void legacySecretsRef_readsEnvironmentVariable() {
        assertThat(resolver.resolve("CANAL_TOKEN", "GLOBAL", "Meta")).isEqualTo("token-env");
    }

    @Test
    void withoutChannelToken_fallsBackToGlobal() {
        assertThat(resolver.resolve(null, "GLOBAL", "Meta")).isEqualTo("token-global");
        assertThat(resolver.resolve("NAO_EXISTE", "GLOBAL", "Meta")).isEqualTo("token-global");
    }

    @Test
    void nothingConfigured_throwsWithEnvName() {
        assertThatThrownBy(() -> resolver.resolve(null, "OUTRA", "Meta"))
                .isInstanceOf(OmnichannelProviderException.class)
                .hasMessageContaining("OUTRA");
    }

    @Test
    void unreadableEncryptedCredential_doesNotFallBackSilently() {
        String ref = "enc:" + new TenantSecretCipher("outra", "", "x", false).encrypt("t");
        assertThatThrownBy(() -> resolver.resolve(ref, "GLOBAL", "Meta"))
                .isInstanceOf(OmnichannelProviderException.class)
                .hasMessageContaining("cadastre o token");
    }
}
