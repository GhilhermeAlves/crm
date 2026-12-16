package com.becommerce.crm.integration.application;

import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.integration.application.PlatformDtos.ApiKeyRequest;
import com.becommerce.crm.integration.application.PlatformDtos.ApiKeyResponse;
import com.becommerce.crm.integration.application.PlatformDtos.ApiPackage;
import com.becommerce.crm.integration.infrastructure.PlatformRepository;
import com.becommerce.crm.integration.infrastructure.PlatformRepository.ApiKeyRow;
import com.becommerce.crm.integration.infrastructure.PlatformRepository.ResolvedKey;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chaves de API {@code dx_live_<hex>}: só o SHA-256 fica no banco. As permissões são
 * as dos pacotes escolhidos, e só pacotes que quem cria já tem (CRM_ADMIN tem todos).
 */
@Service
public class ApiKeyService {

    public static final String PREFIX = "dx_live_";
    public static final String MCP_PERMISSION = "mcp:use";
    static final int MAX_ACTIVE = 20;
    private static final SecureRandom RANDOM = new SecureRandom();

    public static final List<ApiPackage> PACKAGES = List.of(
            new ApiPackage("contatos", "Contatos", List.of("contact:read", "contact:create", "contact:update")),
            new ApiPackage("conversas", "Conversas", List.of("omnichannel:read", "omnichannel:send")),
            new ApiPackage("negocios", "Negócios", List.of("pipeline:view", "opportunity:read",
                    "opportunity:create", "opportunity:update", "opportunity:move")),
            new ApiPackage("tarefas", "Tarefas", List.of("task:read", "task:create", "task:update")),
            new ApiPackage("agenda", "Agenda", List.of("appointment:read", "appointment:create",
                    "appointment:update")),
            new ApiPackage("atividades", "Atividades (só consulta)", List.of("activity:read")),
            new ApiPackage("financeiro", "Financeiro (só consulta)", List.of("finance:read")),
            new ApiPackage("estoque", "Estoque (só consulta)", List.of("inventory:read")),
            new ApiPackage("catalogo", "Catálogo (só consulta)", List.of("catalog:read")),
            new ApiPackage("mcp", "Servidor MCP", List.of(MCP_PERMISSION)));

    private final PlatformRepository repository;

    public ApiKeyService(PlatformRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ApiKeyResponse> list(UUID companyId) {
        return IntegrationTenant.in(companyId, () -> repository.listKeys(companyId).stream()
                .map(r -> toResponse(r, null)).toList());
    }

    @Transactional
    public ApiKeyResponse create(CurrentUser user, ApiKeyRequest request) {
        UUID companyId = user.companyId();
        List<String> permissions = new ArrayList<>(new LinkedHashSet<>(expand(request.packages())));
        boolean admin = user.roles().contains("CRM_ADMIN") || user.isPlatformAdmin();
        for (String p : permissions) {
            if (!admin && !MCP_PERMISSION.equals(p) && !user.permissions().contains(p)) {
                throw new OmnichannelValidationException("Você não tem a permissão " + p
                        + " e não pode criar chave com ela.");
            }
        }
        return IntegrationTenant.in(companyId, () -> {
            if (repository.countActiveKeys(companyId) >= MAX_ACTIVE) {
                throw new OmnichannelValidationException("Limite de " + MAX_ACTIVE + " chaves ativas.");
            }
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            String key = PREFIX + HexFormat.of().formatHex(bytes);
            UUID id = UUID.randomUUID();
            String prefix = key.substring(0, PREFIX.length() + 8);
            repository.insertKey(companyId, id, request.name().trim(), prefix, sha256(key), permissions,
                    user.userId());
            return new ApiKeyResponse(id, request.name().trim(), prefix, packagesOf(permissions), null, null, null,
                    key);
        });
    }

    @Transactional
    public void revoke(UUID companyId, UUID id) {
        IntegrationTenant.in(companyId, () -> {
            if (!repository.revokeKey(companyId, id)) {
                throw new OmnichannelNotFoundException(id, "Chave");
            }
            return null;
        });
    }

    /** Chamado pelo filtro, antes de existir empresa na sessão. */
    public Optional<ResolvedKey> authenticate(String key) {
        if (key == null || !key.startsWith(PREFIX) || key.length() != PREFIX.length() + 64) {
            return Optional.empty();
        }
        Optional<ResolvedKey> resolved = repository.resolveKey(sha256(key));
        resolved.ifPresent(r -> {
            try {
                IntegrationTenant.in(r.companyId(), () -> {
                    repository.touchKey(r.companyId(), r.keyId());
                    return null;
                });
            } catch (RuntimeException ignored) {
                // "último uso" não pode barrar a requisição
            }
        });
        return resolved;
    }

    static List<String> expand(List<String> packages) {
        List<String> out = new ArrayList<>();
        for (String key : packages) {
            ApiPackage pack = PACKAGES.stream().filter(p -> p.key().equals(key)).findFirst()
                    .orElseThrow(() -> new OmnichannelValidationException("Pacote desconhecido: " + key));
            out.addAll(pack.permissions());
        }
        return out;
    }

    static List<String> packagesOf(List<String> permissions) {
        Set<String> have = Set.copyOf(permissions);
        return PACKAGES.stream().filter(p -> have.containsAll(p.permissions())).map(ApiPackage::key).toList();
    }

    public static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static ApiKeyResponse toResponse(ApiKeyRow r, String key) {
        return new ApiKeyResponse(r.id(), r.name(), r.keyPrefix(), packagesOf(r.scopes()), r.lastUsedAt(),
                r.revokedAt(), r.createdAt(), key);
    }
}
