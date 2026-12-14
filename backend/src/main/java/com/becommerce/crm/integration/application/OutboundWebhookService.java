package com.becommerce.crm.integration.application;

import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.integration.application.PlatformDtos.OutboundWebhookRequest;
import com.becommerce.crm.integration.application.PlatformDtos.OutboundWebhookResponse;
import com.becommerce.crm.integration.infrastructure.PlatformRepository;
import com.becommerce.crm.integration.infrastructure.PlatformRepository.OutboundRow;
import com.becommerce.crm.integration.infrastructure.SafeHttpExecutor;
import com.becommerce.crm.shared.integration.IntegrationEvent;
import com.becommerce.crm.shared.security.crypto.TenantSecretCipher;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Conexões › Enviar avisos: cadastro e escolha de quem recebe cada evento. */
@Service
public class OutboundWebhookService {

    static final int MAX_PER_COMPANY = 50;
    static final Set<String> FILTER_KEYS = Set.of("pipeline_id", "stage_id", "tag_id", "assignee_id");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PlatformRepository repository;
    private final TenantSecretCipher cipher;
    private final SafeHttpExecutor http;

    public OutboundWebhookService(PlatformRepository repository, TenantSecretCipher cipher, SafeHttpExecutor http) {
        this.repository = repository;
        this.cipher = cipher;
        this.http = http;
    }

    @Transactional(readOnly = true)
    public List<OutboundWebhookResponse> list(UUID companyId) {
        return IntegrationTenant.in(companyId, () -> repository.listOutbound(companyId).stream()
                .map(r -> toResponse(r, null)).toList());
    }

    @Transactional
    public OutboundWebhookResponse create(UUID companyId, OutboundWebhookRequest request, UUID userId) {
        return IntegrationTenant.in(companyId, () -> {
            if (repository.countOutbound(companyId) >= MAX_PER_COMPANY) {
                throw new OmnichannelValidationException("Limite de " + MAX_PER_COMPANY + " avisos atingido.");
            }
            String secret = newSecret();
            OutboundRow row = row(companyId, UUID.randomUUID(), request, cipher.encrypt(secret));
            repository.insertOutbound(row, userId);
            return toResponse(row, secret);
        });
    }

    @Transactional
    public OutboundWebhookResponse update(UUID companyId, UUID id, OutboundWebhookRequest request) {
        return IntegrationTenant.in(companyId, () -> {
            OutboundRow current = repository.findOutbound(companyId, id)
                    .orElseThrow(() -> new OmnichannelNotFoundException(id, "Aviso"));
            OutboundRow row = row(companyId, id, request, current.encryptedSecret());
            repository.updateOutbound(row);
            return toResponse(row, null);
        });
    }

    @Transactional
    public OutboundWebhookResponse rotateSecret(UUID companyId, UUID id) {
        return IntegrationTenant.in(companyId, () -> {
            OutboundRow current = repository.findOutbound(companyId, id)
                    .orElseThrow(() -> new OmnichannelNotFoundException(id, "Aviso"));
            String secret = newSecret();
            repository.rotateOutboundSecret(companyId, id, cipher.encrypt(secret));
            return toResponse(current, secret);
        });
    }

    @Transactional
    public void delete(UUID companyId, UUID id) {
        IntegrationTenant.in(companyId, () -> {
            if (!repository.deleteOutbound(companyId, id)) {
                throw new OmnichannelNotFoundException(id, "Aviso");
            }
            return null;
        });
    }

    /** Avisos ativos que assinam o evento e passam nos filtros (número e E entre os filtros). */
    @Transactional(readOnly = true)
    public List<OutboundRow> subscribers(IntegrationEvent event) {
        return IntegrationTenant.in(event.companyId(), () -> repository.activeOutboundFor(event.companyId(),
                event.type()).stream().filter(r -> matches(r, event.scope())).toList());
    }

    static boolean matches(OutboundRow row, IntegrationEvent.Scope scope) {
        if (!row.channelIds().isEmpty() && scope.channelId() != null && !row.channelIds().contains(scope.channelId())) {
            return false;
        }
        Map<String, String> f = row.filters() == null ? Map.of() : row.filters();
        return same(f.get("pipeline_id"), scope.pipelineId())
                && same(f.get("stage_id"), scope.stageId())
                && same(f.get("assignee_id"), scope.assigneeId())
                && (blank(f.get("tag_id")) || scope.tagIds().stream().anyMatch(t -> t.toString().equals(f.get("tag_id"))));
    }

    private static boolean same(String wanted, UUID actual) {
        return blank(wanted) || (actual != null && actual.toString().equals(wanted));
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    public String secretOf(OutboundRow row) {
        return cipher.decrypt(row.encryptedSecret());
    }

    private OutboundRow row(UUID companyId, UUID id, OutboundWebhookRequest request, String encryptedSecret) {
        String url = request.url().trim();
        http.validate(url);
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            throw new OmnichannelValidationException("Informe um endereço http ou https.");
        }
        List<String> events = request.events().stream().distinct().toList();
        for (String e : events) {
            if (!OutboundEventCatalog.TYPES.contains(e)) {
                throw new OmnichannelValidationException("Evento desconhecido: " + e);
            }
        }
        Map<String, String> filters = new LinkedHashMap<>();
        if (request.filters() != null) {
            request.filters().forEach((k, v) -> {
                if (!FILTER_KEYS.contains(k)) {
                    throw new OmnichannelValidationException("Filtro desconhecido: " + k);
                }
                if (v != null && !v.isBlank()) {
                    UUID.fromString(v.trim());
                    filters.put(k, v.trim());
                }
            });
        }
        return new OutboundRow(id, companyId, url, request.channelIds() == null ? List.of()
                : request.channelIds().stream().distinct().toList(), blankToNull(request.description()), filters,
                events, encryptedSecret, request.active() == null || request.active(), null);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String newSecret() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return "whsec_" + HexFormat.of().formatHex(bytes);
    }

    private static OutboundWebhookResponse toResponse(OutboundRow r, String secret) {
        return new OutboundWebhookResponse(r.id(), r.url(), r.channelIds(), r.description(), r.filters(),
                r.events(), r.active(), r.createdAt(), secret);
    }
}
