package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AiCredentialDtos.AiCredentialStatus;
import com.becommerce.crm.automation.ai.application.dto.AiCredentialDtos.AiModelOptions;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import com.becommerce.crm.automation.ai.application.port.output.AiCredentialRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiCredentialRepository.StoredCredential;
import com.becommerce.crm.automation.ai.application.port.output.OpenAiKeyValidator;
import com.becommerce.crm.automation.ai.domain.AiAgentValidationException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Cadastro, teste e remoção da chave da OpenAI da empresa. */
@Service
public class AiCredentialService {

    private final AiCredentialRepository repository;
    private final AiKeyCipher cipher;
    private final OpenAiKeyValidator validator;
    private final OpenAiKeyResolver resolver;

    /** A lista da OpenAI muda pouco: guarda por empresa para não consultar a cada tela. */
    private static final Duration MODELS_TTL = Duration.ofMinutes(30);
    private final Map<UUID, CachedModels> modelsCache = new ConcurrentHashMap<>();

    private record CachedModels(AiModelOptions options, Instant at) { }

    public AiCredentialService(AiCredentialRepository repository, AiKeyCipher cipher,
                               OpenAiKeyValidator validator, OpenAiKeyResolver resolver) {
        this.repository = repository;
        this.cipher = cipher;
        this.validator = validator;
        this.resolver = resolver;
    }

    public AiCredentialStatus status(UUID companyId, boolean canManagePlatformAccess) {
        Optional<StoredCredential> stored = repository.find(companyId);
        boolean own = stored.map(StoredCredential::hasOwnKey).orElse(false);
        return new AiCredentialStatus(
                own,
                own ? "sk-..." + stored.get().last4() : null,
                stored.map(StoredCredential::validatedAt).orElse(null),
                stored.map(StoredCredential::platformKeyAllowed).orElse(false),
                resolver.source(companyId).name(),
                canManagePlatformAccess);
    }

    /** Testa a chave na OpenAI e só então grava cifrada. */
    public AiCredentialStatus save(UUID companyId, UUID userId, String apiKey, boolean canManagePlatformAccess) {
        String key = apiKey == null ? "" : apiKey.trim();
        if (!key.startsWith("sk-")) {
            throw new AiAgentValidationException("A chave da OpenAI começa com \"sk-\".");
        }
        String problem = validator.validate(key);
        if (problem != null) {
            throw new AiAgentValidationException(problem);
        }
        repository.saveKey(companyId, cipher.encrypt(key), key.substring(key.length() - 4), userId);
        resolver.evict(companyId);
        modelsCache.remove(companyId);
        return status(companyId, canManagePlatformAccess);
    }

    public AiCredentialStatus remove(UUID companyId, UUID userId, boolean canManagePlatformAccess) {
        repository.removeKey(companyId, userId);
        resolver.evict(companyId);
        modelsCache.remove(companyId);
        return status(companyId, canManagePlatformAccess);
    }

    /**
     * Modelos suportados que a chave da empresa (ou da plataforma, se liberada) acessa. Sem chave
     * ou sem resposta da OpenAI, devolve a lista suportada inteira com {@code fromKey=false}.
     */
    public AiModelOptions models(UUID companyId) {
        CachedModels cached = modelsCache.get(companyId);
        if (cached != null && cached.at().plus(MODELS_TTL).isAfter(Instant.now())) {
            return cached.options();
        }
        AiModelOptions options = compatible(companyId);
        if (options.fromKey()) {
            modelsCache.put(companyId, new CachedModels(options, Instant.now()));
        }
        return options;
    }

    private AiModelOptions compatible(UUID companyId) {
        String key;
        try {
            key = resolver.resolve(companyId);
        } catch (RuntimeException e) {
            return new AiModelOptions(AgentSettings.MODEL_OPTIONS, false);
        }
        Optional<Set<String>> available = validator.availableModels(key);
        if (available.isEmpty()) {
            return new AiModelOptions(AgentSettings.MODEL_OPTIONS, false);
        }
        List<String> models = AgentSettings.MODEL_OPTIONS.stream().filter(available.get()::contains).toList();
        return models.isEmpty() ? new AiModelOptions(AgentSettings.MODEL_OPTIONS, false)
                : new AiModelOptions(models, true);
    }

    /** Só o dono do CRM (SUPER_ADMIN) chega aqui: o controller checa. */
    public AiCredentialStatus setPlatformAccess(UUID companyId, UUID userId, boolean allowed) {
        repository.setPlatformKeyAllowed(companyId, allowed, userId);
        resolver.evict(companyId);
        return status(companyId, true);
    }
}
