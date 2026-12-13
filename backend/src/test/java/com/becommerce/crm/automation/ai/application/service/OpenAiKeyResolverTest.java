package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiCredentialRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiCredentialRepository.StoredCredential;
import com.becommerce.crm.automation.ai.application.service.OpenAiKeyResolver.KeySource;
import com.becommerce.crm.automation.ai.domain.AiKeyMissingException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpenAiKeyResolverTest {

    private static final UUID COMPANY = UUID.randomUUID();
    private static final String PLATFORM = "sk-platform-key";

    private final AiCredentialRepository repo = mock(AiCredentialRepository.class);
    private final AiKeyCipher cipher = new AiKeyCipher("teste", "");
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-13T12:00:00Z"), ZoneOffset.UTC);

    private OpenAiKeyResolver resolver(String platformKey) {
        return new OpenAiKeyResolver(repo, cipher, platformKey, clock);
    }

    private static StoredCredential stored(String encrypted, boolean allowed) {
        return new StoredCredential(encrypted, encrypted == null ? null : "abcd", null, allowed, null);
    }

    @Test
    void usaAChavePropriaDaEmpresaMesmoLiberada() {
        when(repo.find(COMPANY)).thenReturn(Optional.of(stored(cipher.encrypt("sk-empresa-1234"), true)));
        OpenAiKeyResolver r = resolver(PLATFORM);
        assertThat(r.resolve(COMPANY)).isEqualTo("sk-empresa-1234");
        assertThat(r.source(COMPANY)).isEqualTo(KeySource.COMPANY);
    }

    @Test
    void semChavePropriaUsaAPlataformaSoSeLiberada() {
        when(repo.find(COMPANY)).thenReturn(Optional.of(stored(null, true)));
        OpenAiKeyResolver r = resolver(PLATFORM);
        assertThat(r.resolve(COMPANY)).isEqualTo(PLATFORM);
        assertThat(r.source(COMPANY)).isEqualTo(KeySource.PLATFORM);
    }

    @Test
    void empresaNovaSemLiberacaoFicaSemIa() {
        when(repo.find(COMPANY)).thenReturn(Optional.empty());
        OpenAiKeyResolver r = resolver(PLATFORM);
        assertThatThrownBy(() -> r.resolve(COMPANY)).isInstanceOf(AiKeyMissingException.class);
        assertThat(r.source(COMPANY)).isEqualTo(KeySource.NONE);
    }

    @Test
    void liberadaMasSemChaveDaPlataformaNoEnvFicaSemIa() {
        when(repo.find(COMPANY)).thenReturn(Optional.of(stored(null, true)));
        assertThatThrownBy(() -> resolver("").resolve(COMPANY)).isInstanceOf(AiKeyMissingException.class);
    }

    @Test
    void chamadaSemEmpresaUsaAPlataforma() {
        assertThat(resolver(PLATFORM).resolve(null)).isEqualTo(PLATFORM);
        assertThatThrownBy(() -> resolver(null).resolve(null)).isInstanceOf(AiKeyMissingException.class);
    }

    @Test
    void guardaEmCacheEEvictLimpa() {
        when(repo.find(COMPANY)).thenReturn(Optional.of(stored(null, true)));
        OpenAiKeyResolver r = resolver(PLATFORM);
        r.resolve(COMPANY);
        r.resolve(COMPANY);
        verify(repo, times(1)).find(COMPANY);
        r.evict(COMPANY);
        r.resolve(COMPANY);
        verify(repo, times(2)).find(COMPANY);
    }
}
