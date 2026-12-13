package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiCredentialRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiCredentialRepository.StoredCredential;
import com.becommerce.crm.automation.ai.domain.AiKeyMissingException;
import com.becommerce.crm.automation.ai.domain.AiProviderException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Decide qual chave da OpenAI cada chamada usa:
 * <ol>
 *   <li>a chave própria da empresa, se cadastrada;</li>
 *   <li>senão a chave da plataforma (.env), só se o dono do CRM liberou a empresa;</li>
 *   <li>senão {@link AiKeyMissingException}.</li>
 * </ol>
 * Chamadas sem empresa (tarefas do sistema) usam a chave da plataforma.
 * A leitura do banco fica em cache curto; salvar/remover limpa o cache da empresa.
 */
@Component
public class OpenAiKeyResolver {

    private static final Logger log = LoggerFactory.getLogger(OpenAiKeyResolver.class);
    private static final Duration TTL = Duration.ofSeconds(60);

    /** De onde vem a chave efetiva da empresa. */
    public enum KeySource { COMPANY, PLATFORM, NONE }

    private final AiCredentialRepository repository;
    private final AiKeyCipher cipher;
    private final String platformKey;
    private final Clock clock;
    private final Map<UUID, Cached> cache = new ConcurrentHashMap<>();

    @Autowired
    public OpenAiKeyResolver(AiCredentialRepository repository, AiKeyCipher cipher,
                             @Value("${app.ai.api-key:}") String platformKey) {
        this(repository, cipher, platformKey, Clock.systemUTC());
    }

    OpenAiKeyResolver(AiCredentialRepository repository, AiKeyCipher cipher, String platformKey, Clock clock) {
        this.repository = repository;
        this.cipher = cipher;
        this.platformKey = platformKey;
        this.clock = clock;
    }

    /** Chave a usar na chamada; lança {@link AiKeyMissingException} se não houver. */
    public String resolve(UUID companyId) {
        if (companyId == null) {
            if (hasPlatformKey()) {
                return platformKey;
            }
            throw new AiKeyMissingException();
        }
        Optional<StoredCredential> stored = load(companyId);
        if (stored.isPresent() && stored.get().hasOwnKey()) {
            try {
                return cipher.decrypt(stored.get().encryptedKey());
            } catch (IllegalStateException e) {
                throw new AiProviderException(e.getMessage(), false);
            }
        }
        if (stored.map(StoredCredential::platformKeyAllowed).orElse(false) && hasPlatformKey()) {
            return platformKey;
        }
        throw new AiKeyMissingException();
    }

    /** Origem da chave efetiva (para a tela), sem expor a chave. */
    public KeySource source(UUID companyId) {
        Optional<StoredCredential> stored = load(companyId);
        if (stored.isPresent() && stored.get().hasOwnKey()) {
            return KeySource.COMPANY;
        }
        if (stored.map(StoredCredential::platformKeyAllowed).orElse(false) && hasPlatformKey()) {
            return KeySource.PLATFORM;
        }
        return KeySource.NONE;
    }

    public boolean hasPlatformKey() {
        return platformKey != null && !platformKey.isBlank();
    }

    public void evict(UUID companyId) {
        cache.remove(companyId);
    }

    private Optional<StoredCredential> load(UUID companyId) {
        Instant now = clock.instant();
        Cached hit = cache.get(companyId);
        if (hit != null && hit.expiresAt().isAfter(now)) {
            return hit.value();
        }
        UUID previous = TenantContext.getCompanyId();
        try {
            TenantContext.setCompanyId(companyId);
            Optional<StoredCredential> value = repository.find(companyId);
            cache.put(companyId, new Cached(value, now.plus(TTL)));
            return value;
        } catch (RuntimeException e) {
            log.warn("Falha ao ler a chave de IA da empresa {}: {}", companyId, e.getMessage());
            throw new AiProviderException("Não foi possível ler a chave da OpenAI da empresa.", false);
        } finally {
            if (previous != null) {
                TenantContext.setCompanyId(previous);
            } else {
                TenantContext.clearCompanyId();
            }
        }
    }

    private record Cached(Optional<StoredCredential> value, Instant expiresAt) { }
}
