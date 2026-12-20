package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AiCredentialDtos.AiCredentialStatus;
import com.becommerce.crm.automation.ai.application.port.output.AiCredentialRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiCredentialRepository.StoredCredential;
import com.becommerce.crm.automation.ai.application.port.output.OpenAiKeyValidator;
import com.becommerce.crm.automation.ai.domain.AiAgentValidationException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiCredentialServiceTest {

    private static final UUID COMPANY = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();
    private static final String KEY = "sk-proj-abcdefghijklmnop1234";

    private final AiCredentialRepository repo = mock(AiCredentialRepository.class);
    private final OpenAiKeyValidator validator = mock(OpenAiKeyValidator.class);
    private final AiKeyCipher cipher = new AiKeyCipher("teste", "");
    private final OpenAiKeyResolver resolver = mock(OpenAiKeyResolver.class);
    private final AiCredentialService service = new AiCredentialService(repo, cipher, validator, resolver);

    @Test
    void salvaCifradaSoDepoisDeTestarAChave() {
        when(resolver.source(COMPANY)).thenReturn(OpenAiKeyResolver.KeySource.COMPANY);
        when(repo.find(COMPANY)).thenReturn(Optional.of(new StoredCredential("x", "1234", null, false, null)));

        AiCredentialStatus status = service.save(COMPANY, USER, "  " + KEY + " ", false);

        ArgumentCaptor<String> encrypted = ArgumentCaptor.forClass(String.class);
        verify(repo).saveKey(eq(COMPANY), encrypted.capture(), eq("1234"), eq(USER));
        assertThat(encrypted.getValue()).doesNotContain(KEY);
        assertThat(cipher.decrypt(encrypted.getValue())).isEqualTo(KEY);
        verify(resolver).evict(COMPANY);
        assertThat(status.keyHint()).isEqualTo("sk-...1234");
        assertThat(status.source()).isEqualTo("COMPANY");
    }

    @Test
    void recusaChaveQueAOpenAiNaoAceita() {
        when(validator.validate(KEY)).thenReturn("A OpenAI recusou a chave.");
        assertThatThrownBy(() -> service.save(COMPANY, USER, KEY, false))
                .isInstanceOf(AiAgentValidationException.class)
                .hasMessageContaining("recusou");
        verify(repo, never()).saveKey(any(), any(), any(), any());
    }

    @Test
    void recusaTextoQueNaoEChaveDaOpenAi() {
        assertThatThrownBy(() -> service.save(COMPANY, USER, "minha-senha-qualquer-123", false))
                .isInstanceOf(AiAgentValidationException.class);
        verify(validator, never()).validate(any());
    }

    @Test
    void statusNuncaDevolveAChave() {
        when(resolver.source(COMPANY)).thenReturn(OpenAiKeyResolver.KeySource.PLATFORM);
        when(repo.find(COMPANY)).thenReturn(Optional.of(new StoredCredential(null, null, null, true, null)));
        AiCredentialStatus status = service.status(COMPANY, true);
        assertThat(status.hasOwnKey()).isFalse();
        assertThat(status.keyHint()).isNull();
        assertThat(status.platformKeyAllowed()).isTrue();
        assertThat(status.canManagePlatformAccess()).isTrue();
    }

    @Test
    void liberarPlataformaLimpaOCache() {
        when(resolver.source(COMPANY)).thenReturn(OpenAiKeyResolver.KeySource.PLATFORM);
        when(repo.find(COMPANY)).thenReturn(Optional.empty());
        service.setPlatformAccess(COMPANY, USER, true);
        verify(repo).setPlatformKeyAllowed(COMPANY, true, USER);
        verify(resolver).evict(COMPANY);
    }

    @Test
    void modelsAreTheSupportedOnesTheKeyCanUse() {
        when(resolver.resolve(COMPANY)).thenReturn(KEY);
        when(validator.availableModels(KEY)).thenReturn(java.util.Optional.of(
                java.util.Set.of("gpt-4o-mini", "gpt-4o", "whisper-1", "dall-e-3")));

        var options = service.models(COMPANY);

        org.assertj.core.api.Assertions.assertThat(options.models()).containsExactly("gpt-4o-mini", "gpt-4o");
        org.assertj.core.api.Assertions.assertThat(options.fromKey()).isTrue();
    }

    @Test
    void withoutKeyTheSupportedListIsShown() {
        when(resolver.resolve(COMPANY)).thenThrow(new RuntimeException("sem chave"));

        var options = service.models(COMPANY);

        org.assertj.core.api.Assertions.assertThat(options.models())
                .containsExactly("gpt-4o-mini", "gpt-4.1-mini", "gpt-4o", "gpt-4.1");
        org.assertj.core.api.Assertions.assertThat(options.fromKey()).isFalse();
    }
}
